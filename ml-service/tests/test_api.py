"""Teste pytest pentru endpoint-urile serviciului ML ResQ (SPEC 8.8)."""

from __future__ import annotations

from collections.abc import Iterator
from contextlib import contextmanager
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys

from fastapi.testclient import TestClient
import joblib
import pytest

from app import main as ml_main
from training.antreneaza import LACAT_ARTEFACTE, antreneaza_tot, curata_versiuni_vechi, listeaza_versiuni_urgenta

RADACINA_ML = Path(__file__).resolve().parent.parent
TOKEN = "token-de-test-1234567890"


# ------------------------------------------------------------------ fixture-uri

@pytest.fixture(scope="session")
def artefacte_initiale(tmp_path_factory: pytest.TempPathFactory) -> Path:
    """Antrenare rapidă o singură dată; fiecare test primește o copie proprie."""
    director = tmp_path_factory.mktemp("artefacte_initiale")
    antreneaza_tot(rapid=True, director=director)
    return director


@pytest.fixture()
def director(artefacte_initiale: Path, tmp_path: Path) -> Path:
    copie = tmp_path / "artifacts"
    shutil.copytree(artefacte_initiale, copie)
    return copie


@pytest.fixture(autouse=True)
def env_curat(monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.delenv("ML_INTERNAL_TOKEN", raising=False)
    monkeypatch.delenv("ML_URGENTA_VERSIUNE", raising=False)


@contextmanager
def _porneste(director: Path) -> Iterator[TestClient]:
    ml_main.stare = ml_main.StareModele(director=director)
    with TestClient(ml_main.app) as c:  # rulează lifespan → încărcarea modelelor
        yield c


@pytest.fixture()
def client(director: Path) -> Iterator[TestClient]:
    with _porneste(director) as c:
        yield c


def _istoric(valoare: float = 40.0) -> list[float]:
    return [valoare] * 14


# ------------------------------------------------------------------ sănătate și metrici

def test_health(client: TestClient) -> None:
    r = client.get("/health")
    assert r.status_code == 200
    assert r.json() == {"status": "ok", "modeleIncarcate": True, "versiuneUrgenta": 1}


def test_docs_dezactivate_implicit(client: TestClient) -> None:
    assert client.get("/docs").status_code == 404
    assert client.get("/openapi.json").status_code == 404


def test_metrici(client: TestClient) -> None:
    r = client.get("/metrici")
    assert r.status_code == 200
    body = r.json()
    assert body["dateSimulate"] is True
    for cheie in ("stoc", "urgenta", "timpRezolvare", "duplicate"):
        assert "model" in body[cheie]
        assert "baseline" in body[cheie]
    assert len(body["urgenta"]["model"]["matriceConfuzie"]) == 4
    grupat = body["urgenta"]["evaluareGrupata"]
    assert 0.0 <= grupat["model"]["f1Macro"] <= 1.0
    assert grupat["situatiiTest"] > 0
    assert body["urgenta"]["mostreUniceFolosite"] <= body["urgenta"]["mostreGenerate"]
    assert 0.0 <= body["timpRezolvare"]["interval"]["acoperireEmpirica"] <= 1.0


# ------------------------------------------------------------------ autentificare internă (contract 1)

def test_auth_token_obligatoriu_cand_e_setat(director: Path, monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.setenv("ML_INTERNAL_TOKEN", TOKEN)
    with _porneste(director) as c:
        corp = {"descriere": "Persoana inconstienta, apa creste rapid"}
        assert c.post("/predict/urgenta", json=corp).status_code == 401
        assert c.post("/predict/urgenta", json=corp, headers={"X-Internal-Token": "gresit"}).status_code == 401
        assert c.get("/metrici").status_code == 401
        assert c.post("/predict/urgenta", json=corp, headers={"X-Internal-Token": TOKEN}).status_code == 200
        assert c.get("/metrici", headers={"X-Internal-Token": TOKEN}).status_code == 200
        # /health rămâne public (healthcheck Docker)
        assert c.get("/health").status_code == 200


def test_auth_dezactivat_fara_token(client: TestClient) -> None:
    r = client.post("/predict/urgenta", json={"descriere": "Avem nevoie de paturi"})
    assert r.status_code == 200


# ------------------------------------------------------------------ stoc

def test_predict_stoc(client: TestClient) -> None:
    r = client.post(
        "/predict/stoc",
        json={
            "stocuri": [
                {"stocId": 10, "adapostId": 1, "resursaTip": "APA", "cantitateCurenta": 120,
                 "ocupareCurenta": 50, "istoricIesiri14Zile": [40, 45, 50, 42, 48, 52, 55, 41, 44, 47, 49, 50, 46, 48]},
                {"stocId": 11, "adapostId": 1, "resursaTip": "ALIMENT", "cantitateCurenta": 0,
                 "ocupareCurenta": 50, "istoricIesiri14Zile": _istoric(20)},
                {"stocId": 12, "adapostId": 2, "resursaTip": "MEDICAMENT", "cantitateCurenta": 30,
                 "ocupareCurenta": 0, "istoricIesiri14Zile": _istoric(0)},
            ]
        },
    )
    assert r.status_code == 200
    prognoze = r.json()["prognoze"]
    assert [p["stocId"] for p in prognoze] == [10, 11, 12]
    assert prognoze[0]["consumZilnicEstimat"] > 0
    assert prognoze[0]["zileRamase"] > 0
    assert prognoze[1]["zileRamase"] == 0.0
    # Istoric doar cu zerouri: nu există prognoză (contract 4)
    assert prognoze[2]["zileRamase"] is None
    assert prognoze[2]["consumZilnicEstimat"] == 0.0


@pytest.mark.parametrize(
    "modificare",
    [
        {"istoricIesiri14Zile": [40.0] * 13},
        {"istoricIesiri14Zile": [40.0] * 15},
        {"istoricIesiri14Zile": [40.0] * 13 + [-1.0]},
        {"resursaTip": "BENZINA"},
        {"cantitateCurenta": -5},
    ],
)
def test_predict_stoc_422(client: TestClient, modificare: dict) -> None:
    item = {"adapostId": 1, "resursaTip": "APA", "cantitateCurenta": 10, "istoricIesiri14Zile": _istoric()}
    item.update(modificare)
    assert client.post("/predict/stoc", json={"stocuri": [item]}).status_code == 422


@pytest.mark.parametrize("literal", ["NaN", "Infinity", "-Infinity"])
def test_predict_stoc_respinge_nan_inf(client: TestClient, literal: str) -> None:
    istoric = ", ".join(["1.0"] * 13 + [literal])
    corp = (
        '{"stocuri": [{"adapostId": 1, "resursaTip": "APA", "cantitateCurenta": 10, '
        f'"istoricIesiri14Zile": [{istoric}]}}]}}'
    )
    r = client.post("/predict/stoc", content=corp, headers={"Content-Type": "application/json"})
    assert r.status_code == 422


def test_predict_stoc_limita_lista(client: TestClient) -> None:
    item = {"adapostId": 1, "resursaTip": "APA", "cantitateCurenta": 10, "istoricIesiri14Zile": _istoric()}
    assert client.post("/predict/stoc", json={"stocuri": [item] * 2001}).status_code == 422


# ------------------------------------------------------------------ urgență

def test_predict_urgenta_critic_si_scazut(client: TestClient) -> None:
    r_critic = client.post(
        "/predict/urgenta",
        json={"descriere": "Persoană inconștientă, sângerează abundent, apa crește rapid, suntem blocați pe acoperiș!"},
    )
    assert r_critic.status_code == 200
    b_critic = r_critic.json()
    assert b_critic["nivelSugerat"] == "CRITIC"
    assert 0.0 < b_critic["incredere"] <= 1.0
    assert len(b_critic["cuvinteCheie"]) > 0

    r_scazut = client.post(
        "/predict/urgenta",
        json={"descriere": "Solicităm pături suplimentare și produse de igienă, nu este urgență medicală."},
    )
    assert r_scazut.status_code == 200
    assert r_scazut.json()["nivelSugerat"] == "SCAZUT"


def test_predict_urgenta_422(client: TestClient) -> None:
    assert client.post("/predict/urgenta", json={"descriere": ""}).status_code == 422
    assert client.post("/predict/urgenta", json={"descriere": "x" * 2501}).status_code == 422


# ------------------------------------------------------------------ timp rezolvare

CERERE_TIMP = {
    "nivelUrgenta": "CRITIC",
    "judetCod": "GL",
    "nrPersoane": 4,
    "areRaniti": True,
    "oraDinZi": 14,
    "cereriActiveJudet": 8,
    "voluntariDisponibiliJudet": 3,
}


def test_predict_timp_rezolvare(client: TestClient) -> None:
    r = client.post("/predict/timp-rezolvare", json=CERERE_TIMP)
    assert r.status_code == 200
    body = r.json()
    assert body["minuteEstimate"] >= 15
    assert len(body["interval"]) == 2
    assert body["interval"][0] <= body["minuteEstimate"] <= body["interval"][1]


def test_predict_timp_judet_necunoscut_la_antrenare(client: TestClient) -> None:
    r = client.post("/predict/timp-rezolvare", json={**CERERE_TIMP, "judetCod": "MM"})
    assert r.status_code == 200


@pytest.mark.parametrize(
    "modificare",
    [{"nivelUrgenta": "EXTREM"}, {"oraDinZi": 24}, {"nrPersoane": 0}, {"judetCod": "G1"}, {"judetCod": ""}],
)
def test_predict_timp_422(client: TestClient, modificare: dict) -> None:
    assert client.post("/predict/timp-rezolvare", json={**CERERE_TIMP, **modificare}).status_code == 422


_SCRIPT_TIMP = """
import json, sys
from pathlib import Path
from app.models.timp_rezolvare import ModelTimpRezolvare
from app.schemas import PredictieTimpRequest
m = ModelTimpRezolvare(Path(sys.argv[1]))
rez = [m.prezice(PredictieTimpRequest(nivelUrgenta="MEDIU", judetCod=j, nrPersoane=3, oraDinZi=10,
       cereriActiveJudet=12, voluntariDisponibiliJudet=2)).model_dump(mode="json") for j in ["GL", "B", "CJ", "MM"]]
print(json.dumps(rez))
"""


def test_codificare_judet_stabila_intre_procese(director: Path) -> None:
    """Înainte se folosea hash(judet) % 10, care diferă între procese (PYTHONHASHSEED)."""
    rezultate = []
    for seed in ("1", "2", "12345"):
        env = {**os.environ, "PYTHONHASHSEED": seed}
        out = subprocess.run(
            [sys.executable, "-c", _SCRIPT_TIMP, str(director / "timp_rezolvare_v1.joblib")],
            cwd=RADACINA_ML, env=env, capture_output=True, text=True, timeout=120, check=True,
        )
        rezultate.append(json.loads(out.stdout))
    assert rezultate[0] == rezultate[1] == rezultate[2]


# ------------------------------------------------------------------ duplicate

def test_detect_duplicate(client: TestClient) -> None:
    r = client.post(
        "/detect/duplicate",
        json={
            "cereri": [
                {"id": 101, "latitudine": 45.435, "longitudine": 28.008, "dataCreare": "2026-12-08T10:00:00",
                 "descriere": "Apa a intrat in curte pe strada Dunarii, avem nevoie de apa potabila si conserve."},
                {"id": 102, "latitudine": 45.4355, "longitudine": 28.0084, "dataCreare": "2026-12-08T10:25:00.123456789",
                 "descriere": "Inundatie pe strada Dunarii, apa in curte, cerem apa potabila si conserve."},
                {"id": 103, "latitudine": 45.4356, "longitudine": 28.0085, "dataCreare": "2026-12-08T10:30:00",
                 "descriere": "Solicitam paturi si sapun pentru sala de sport din cartierul nou."},
            ]
        },
    )
    assert r.status_code == 200
    grupuri = r.json()["grupuri"]
    assert len(grupuri) == 1
    assert grupuri[0]["cereriIds"] == [101, 102]
    assert grupuri[0]["scorSimilaritate"] >= 0.5


@pytest.mark.parametrize(
    "modificare",
    [{"latitudine": 91}, {"longitudine": -181}, {"dataCreare": "ieri"}, {"latitudine": "NaN"}],
)
def test_detect_duplicate_422(client: TestClient, modificare: dict) -> None:
    baza = {"id": 1, "latitudine": 45.0, "longitudine": 28.0, "dataCreare": "2026-12-08T10:00:00", "descriere": "apa"}
    corp = {"cereri": [{**baza, **modificare}, {**baza, "id": 2}]}
    assert client.post("/detect/duplicate", json=corp).status_code == 422


def test_detect_duplicate_limita_lista(client: TestClient) -> None:
    baza = {"latitudine": 45.0, "longitudine": 28.0, "dataCreare": "2026-12-08T10:00:00", "descriere": "apa"}
    corp = {"cereri": [{**baza, "id": i} for i in range(501)]}
    assert client.post("/detect/duplicate", json=corp).status_code == 422


# ------------------------------------------------------------------ reantrenare (SPEC 8.6, contract 3)

def _corecturi_consistente(director: Path, n: int = 12) -> list[dict]:
    """Exemple corect etichetate (din setul de antrenare) — reantrenarea nu are motiv să scadă F1."""
    split = joblib.load(director / "urgenta_split.joblib")
    return [
        {"id": 1000 + i, "descriere": split["x_train"][i], "nivelCorectat": split["y_train"][i]}
        for i in range(n)
    ]


def test_retrain_accepta_versioneaza_si_reincarca(client: TestClient, director: Path) -> None:
    corecturi = _corecturi_consistente(director)
    r = client.post("/retrain/urgenta", json={"corecturi": corecturi, "pondereCorecturi": 3.0})
    assert r.status_code == 200
    body = r.json()
    assert body["acceptat"] is True, body["motiv"]
    assert body["versiuneActiva"] == 2
    assert body["corecturiPrimite"] == len(corecturi)
    assert body["f1Nou"] >= body["f1Vechi"]
    assert (director / "urgenta_v2.joblib").exists()
    assert not list(director.glob("*.tmp")), "au rămas fișiere temporare"

    # Versiunea scrisă e cea încărcată în memorie, iar metricile o reflectă
    assert client.get("/health").json()["versiuneUrgenta"] == 2
    metrici = client.get("/metrici").json()
    assert metrici["urgenta"]["versiune"] == 2
    assert metrici["urgenta"]["corecturiIncluse"] == len(corecturi)

    # Reîncercare cu aceleași id-uri (ex. timeout în backend): idempotent, fără versiune nouă
    r2 = client.post("/retrain/urgenta", json={"corecturi": corecturi, "pondereCorecturi": 3.0})
    assert r2.status_code == 200
    assert r2.json()["acceptat"] is True
    assert r2.json()["versiuneActiva"] == 2
    assert not (director / "urgenta_v3.joblib").exists()
    assert client.get("/metrici").json()["urgenta"]["corecturiIncluse"] == len(corecturi)


def test_retrain_respinge_cand_f1_scade(client: TestClient, director: Path) -> None:
    split = joblib.load(director / "urgenta_split.joblib")
    gresit = {"CRITIC": "SCAZUT", "SCAZUT": "CRITIC", "RIDICAT": "SCAZUT", "MEDIU": "CRITIC"}
    # Etichete inversate pe texte din test, cu pondere maximă: F1 pe test trebuie să scadă
    corecturi = [
        {"id": i, "descriere": x, "nivelCorectat": gresit[y]}
        for i, (x, y) in enumerate(zip(split["x_test"][:60], split["y_test"][:60]))
    ]
    r = client.post("/retrain/urgenta", json={"corecturi": corecturi, "pondereCorecturi": 20.0})
    assert r.status_code == 200
    body = r.json()
    assert body["acceptat"] is False
    assert body["versiuneActiva"] == 1
    assert body["f1Nou"] < body["f1Vechi"]
    assert not (director / "urgenta_v2.joblib").exists()
    assert client.get("/health").json()["versiuneUrgenta"] == 1


def test_retrain_fara_corecturi(client: TestClient) -> None:
    r = client.post("/retrain/urgenta", json={"corecturi": []})
    assert r.status_code == 200
    assert r.json()["acceptat"] is False


def test_retrain_concurent_409(client: TestClient) -> None:
    assert LACAT_ARTEFACTE.acquire(blocking=False)
    try:
        r = client.post("/retrain/urgenta", json={"corecturi": [{"descriere": "apa", "nivelCorectat": "MEDIU"}]})
        assert r.status_code == 409
    finally:
        LACAT_ARTEFACTE.release()


def test_retrain_422(client: TestClient) -> None:
    assert client.post("/retrain/urgenta", json={"corecturi": [{"descriere": "x", "nivelCorectat": "MARE"}]}).status_code == 422
    assert client.post("/retrain/urgenta", json={"corecturi": [], "pondereCorecturi": 0.5}).status_code == 422


def test_curata_versiuni_vechi_pastreaza_v1_si_activa(tmp_path: Path) -> None:
    for v in range(1, 9):
        (tmp_path / f"urgenta_v{v}.joblib").write_bytes(b"x")
    sterse = curata_versiuni_vechi(tmp_path, versiune_activa=8, maxim=5)
    ramase = sorted(v for v, _ in listeaza_versiuni_urgenta(tmp_path))
    assert ramase == [1, 5, 6, 7, 8]
    assert sorted(sterse) == [2, 3, 4]


# ------------------------------------------------------------------ încărcare și stare degradată (contract 5)

def test_health_degraded_cand_lipseste_un_model(director: Path) -> None:
    (director / "stoc_v1.joblib").unlink()
    with _porneste(director) as c:
        body = c.get("/health").json()
        assert body["status"] == "degraded"
        assert body["modeleIncarcate"] is False
        r = c.post("/predict/stoc", json={"stocuri": [
            {"adapostId": 1, "resursaTip": "APA", "cantitateCurenta": 10, "istoricIesiri14Zile": _istoric()}]})
        assert r.status_code == 503
        # Celelalte modele merg în continuare; nu s-a reantrenat nimic în cerere
        assert c.post("/predict/urgenta", json={"descriere": "Avem nevoie de apa"}).status_code == 200
    assert not (director / "stoc_v1.joblib").exists()


def test_versiune_corupta_cade_pe_anterioara(director: Path) -> None:
    (director / "urgenta_v2.joblib").write_bytes(b"nu este un model")
    with _porneste(director) as c:
        body = c.get("/health").json()
        assert body["status"] == "degraded"
        assert body["versiuneUrgenta"] == 1
        assert c.post("/predict/urgenta", json={"descriere": "Avem nevoie de apa"}).status_code == 200


def test_versiune_fixata_prin_env(director: Path, monkeypatch: pytest.MonkeyPatch) -> None:
    shutil.copy(director / "urgenta_v1.joblib", director / "urgenta_v2.joblib")
    monkeypatch.setenv("ML_URGENTA_VERSIUNE", "1")
    with _porneste(director) as c:
        body = c.get("/health").json()
        assert body == {"status": "ok", "modeleIncarcate": True, "versiuneUrgenta": 1}


def test_script_antrenare_ruleaza_ca_fisier() -> None:
    """`python training/antreneaza.py` (SPEC 8.1) găsește pachetele app/training fără -m."""
    out = subprocess.run(
        [sys.executable, "training/antreneaza.py", "--help"],
        cwd=RADACINA_ML, capture_output=True, text=True, timeout=120,
    )
    assert out.returncode == 0, out.stderr
    assert "--rapid" in out.stdout
