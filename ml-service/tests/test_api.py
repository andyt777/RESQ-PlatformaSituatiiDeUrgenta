"""Teste pytest pentru toate endpoint-urile serviciului ML ResQ (SPEC 8.8)."""

from __future__ import annotations

from pathlib import Path
from fastapi.testclient import TestClient
import pytest

from app import main as ml_main
from training.antreneaza import antreneaza_tot


@pytest.fixture(scope="module")
def client(tmp_path_factory: pytest.TempPathFactory) -> TestClient:
    art_dir: Path = tmp_path_factory.mktemp("artifacts")
    antreneaza_tot(rapid=True, director=art_dir)
    ml_main.stare = ml_main.StareModele(director=art_dir)
    ml_main.stare.incarca()
    return TestClient(ml_main.app)


def test_health(client: TestClient) -> None:
    r = client.get("/health")
    assert r.status_code == 200
    body = r.json()
    assert body["status"] == "ok"
    assert body["modeleIncarcate"] is True
    assert body["versiuneUrgenta"] >= 1


def test_metrici(client: TestClient) -> None:
    r = client.get("/metrici")
    assert r.status_code == 200
    body = r.json()
    assert body["dateSimulate"] is True
    for cheie in ("stoc", "urgenta", "timpRezolvare", "duplicate"):
        assert cheie in body
        assert "model" in body[cheie]
        assert "baseline" in body[cheie]
    assert len(body["urgenta"]["model"]["matriceConfuzie"]) == 4


def test_predict_stoc(client: TestClient) -> None:
    r = client.post(
        "/predict/stoc",
        json={
            "stocuri": [
                {
                    "stocId": 10,
                    "adapostId": 1,
                    "resursaTip": "APA",
                    "cantitateCurenta": 120,
                    "ocupareCurenta": 50,
                    "istoricIesiri14Zile": [40, 45, 50, 42, 48, 52, 55],
                },
                {
                    "stocId": 11,
                    "adapostId": 1,
                    "resursaTip": "ALIMENT",
                    "cantitateCurenta": 0,
                    "ocupareCurenta": 50,
                    "istoricIesiri14Zile": [20, 22, 25],
                },
            ]
        },
    )
    assert r.status_code == 200
    prognoze = r.json()["prognoze"]
    assert len(prognoze) == 2
    assert prognoze[0]["stocId"] == 10
    assert prognoze[0]["consumZilnicEstimat"] > 0
    assert prognoze[0]["zileRamase"] > 0
    assert prognoze[1]["zileRamase"] == 0.0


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


def test_predict_timp_rezolvare(client: TestClient) -> None:
    r = client.post(
        "/predict/timp-rezolvare",
        json={
            "nivelUrgenta": "CRITIC",
            "judetCod": "GL",
            "nrPersoane": 4,
            "areRaniti": True,
            "oraDinZi": 14,
            "cereriActiveJudet": 8,
            "voluntariDisponibiliJudet": 3,
        },
    )
    assert r.status_code == 200
    body = r.json()
    assert body["minuteEstimate"] >= 15
    assert len(body["interval"]) == 2
    assert body["interval"][0] <= body["minuteEstimate"] <= body["interval"][1]


def test_detect_duplicate(client: TestClient) -> None:
    r = client.post(
        "/detect/duplicate",
        json={
            "cereri": [
                {
                    "id": 101,
                    "latitudine": 45.435,
                    "longitudine": 28.008,
                    "dataCreare": "2026-12-08T10:00:00",
                    "descriere": "Apa a intrat in curte pe strada Dunarii, avem nevoie de apa potabila si conserve.",
                },
                {
                    "id": 102,
                    "latitudine": 45.4355,
                    "longitudine": 28.0084,
                    "dataCreare": "2026-12-08T10:25:00",
                    "descriere": "Inundatie pe strada Dunarii, apa in curte, cerem apa potabila si conserve.",
                },
                {
                    "id": 103,
                    "latitudine": 45.4356,
                    "longitudine": 28.0085,
                    "dataCreare": "2026-12-08T10:30:00",
                    "descriere": "Solicitam paturi si sapun pentru sala de sport din cartierul nou.",
                },
            ]
        },
    )
    assert r.status_code == 200
    grupuri = r.json()["grupuri"]
    assert len(grupuri) == 1
    assert grupuri[0]["cereriIds"] == [101, 102]
    assert grupuri[0]["scorSimilaritate"] >= 0.5


def test_retrain_urgenta_accepta_si_versioneaza(client: TestClient) -> None:
    r = client.post(
        "/retrain/urgenta",
        json={
            "corecturi": [
                {"descriere": "Persoana inconstienta si raniti grav in curte, apa creste rapid", "nivelCorectat": "CRITIC"},
                {"descriere": "Avem nevoie doar de paturi si produse de igiena personala", "nivelCorectat": "SCAZUT"},
            ],
            "pondereCorecturi": 3.0,
        },
    )
    assert r.status_code == 200
    body = r.json()
    assert body["corecturiPrimite"] == 2
    assert "f1Vechi" in body and "f1Nou" in body
    assert body["versiuneActiva"] >= 1
    if body["acceptat"]:
        assert body["versiuneActiva"] == 2
        assert (ml_main.stare.director / "urgenta_v2.joblib").exists()
