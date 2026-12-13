"""
Antrenează cele 4 modele ML ale ResQ pe date simulate (seed fix), le compară cu modele de bază
simple și salvează artefactele .joblib + artifacts/metrici.json (SPEC 8.1–8.7).

Utilizare (din directorul ml-service/):
    python -m training.antreneaza          # set complet (~2400 descrieri)
    python -m training.antreneaza --rapid  # set redus pentru CI rapid
    python training/antreneaza.py          # echivalent (SPEC 8.1)
"""

from __future__ import annotations

import sys
from pathlib import Path

if __package__ in (None, ""):
    # Rulat ca script (python training/antreneaza.py): rădăcina ml-service/ în sys.path,
    # ca importurile "app." și "training." să funcționeze ca la "python -m".
    sys.path.insert(0, str(Path(__file__).resolve().parent.parent))

import argparse
from datetime import datetime, timezone
import json
import logging
import math
import os
import re
import tempfile
import threading
import time
from typing import Any, Callable, NamedTuple

import joblib
import numpy as np
import pandas as pd
from sklearn.compose import ColumnTransformer
from sklearn.dummy import DummyClassifier, DummyRegressor
from sklearn.ensemble import GradientBoostingRegressor, RandomForestRegressor
from sklearn.feature_extraction.text import TfidfVectorizer
from sklearn.linear_model import LogisticRegression
from sklearn.metrics import accuracy_score, confusion_matrix, f1_score, mean_absolute_error, mean_squared_error, r2_score
from sklearn.model_selection import StratifiedGroupKFold, train_test_split
from sklearn.pipeline import Pipeline
from sklearn.preprocessing import OneHotEncoder

from app.models.duplicate import detecteaza_duplicate_din_lista
from app.models.text_util import normalizeaza_text
from app.models.timp_rezolvare import (
    CARACTERISTICI_TIMP,
    PERCENTILA_MAX,
    PERCENTILA_MIN,
    interval_din_arbori,
    predictii_arbori,
)
from training.genereaza_date import (
    NIVELE_URGENTA,
    SEED_IMPLICIT,
    genereaza_date_stoc,
    genereaza_date_timp_rezolvare,
    genereaza_date_urgenta,
    genereaza_set_evaluare_duplicate,
)

log = logging.getLogger("resq.ml.antrenare")

ARTIFACTS_DIR = Path(__file__).resolve().parent.parent / "artifacts"
METRICI_PATH = ARTIFACTS_DIR / "metrici.json"
SPLIT_URGENTA_PATH = ARTIFACTS_DIR / "urgenta_split.joblib"

NUME_STOC = "stoc_v1.joblib"
NUME_TIMP = "timp_rezolvare_v1.joblib"
NUME_SPLIT = "urgenta_split.joblib"
NUME_METRICI = "metrici.json"
_PATTERN_URGENTA = re.compile(r"^urgenta_v(\d+)\.joblib$")

# Câte versiuni ale modelului de urgență se păstrează pe disc (v1 și versiunea activă nu se șterg niciodată)
MAX_VERSIUNI_URGENTA = 5

# Un singur proces scrie artefactele la un moment dat: reantrenarea și antrenarea la pornire
# folosesc acest lacăt. Endpoint-ul de reantrenare îl ia neblocant și răspunde 409 dacă e ocupat.
LACAT_ARTEFACTE = threading.Lock()

CARACTERISTICI_STOC = [
    "media3",
    "media7",
    "consum_pe_persoana",
    "ocupare",
    "zi_saptamana",
    "tip_APA",
    "tip_ALIMENT",
    "tip_MEDICAMENT",
    "tip_ARTICOL_IGIENA",
]


class Corectura(NamedTuple):
    """O corectură a coordonatorului; id-ul (din backend) asigură idempotența (contract 3)."""

    id: int | None
    descriere: str
    nivel: str


class ArtefacteLipsaError(RuntimeError):
    """Artefactele necesare reantrenării lipsesc; nu se antrenează în timpul unei cereri HTTP."""


# ------------------------------------------------------------------ scriere atomică

def _inlocuieste(tmp: Path, destinatie: Path) -> None:
    # Pe Windows os.replace poate eșua scurt dacă un cititor are fișierul deschis
    for incercare in range(5):
        try:
            os.replace(tmp, destinatie)
            return
        except PermissionError:
            if incercare == 4:
                raise
            time.sleep(0.05 * (incercare + 1))


def _scrie_atomic(destinatie: Path, scrie: Callable[[Path], None]) -> None:
    """Scrie într-un fișier temporar din același director, apoi îl redenumește atomic peste destinație."""
    fd, nume_tmp = tempfile.mkstemp(prefix=f".{destinatie.name}.", suffix=".tmp", dir=destinatie.parent)
    os.close(fd)
    tmp = Path(nume_tmp)
    try:
        scrie(tmp)
        os.chmod(tmp, 0o644)  # mkstemp creează cu 0600; artefactele au permisiuni obișnuite
        _inlocuieste(tmp, destinatie)
    finally:
        if tmp.exists():
            tmp.unlink(missing_ok=True)


def scrie_joblib_atomic(obiect: Any, destinatie: Path) -> None:
    _scrie_atomic(destinatie, lambda tmp: joblib.dump(obiect, tmp))


def scrie_json_atomic(date: dict[str, Any], destinatie: Path) -> None:
    text = json.dumps(date, indent=2, ensure_ascii=False)
    _scrie_atomic(destinatie, lambda tmp: tmp.write_text(text + "\n", encoding="utf-8", newline="\n"))


# ------------------------------------------------------------------ versiuni urgență

def listeaza_versiuni_urgenta(director: Path = ARTIFACTS_DIR) -> list[tuple[int, Path]]:
    """Toate fișierele urgenta_v*.joblib, de la cea mai nouă versiune la cea mai veche."""
    if not director.exists():
        return []
    versiuni = []
    for f in director.iterdir():
        m = _PATTERN_URGENTA.match(f.name)
        if m:
            versiuni.append((int(m.group(1)), f))
    return sorted(versiuni, key=lambda v: v[0], reverse=True)


def gaseste_ultima_versiune_urgenta(director: Path = ARTIFACTS_DIR) -> tuple[int, Path | None]:
    """Returnează (versiune, cale) pentru cel mai recent fișier urgenta_v*.joblib."""
    versiuni = listeaza_versiuni_urgenta(director)
    return versiuni[0] if versiuni else (0, None)


def curata_versiuni_vechi(director: Path, versiune_activa: int, maxim: int = MAX_VERSIUNI_URGENTA) -> list[int]:
    """Păstrează cel mult `maxim` versiuni: v1, versiunea activă și cele mai noi. Returnează versiunile șterse."""
    pastrate = {1, versiune_activa}
    for v, _ in listeaza_versiuni_urgenta(director):
        if len(pastrate) >= maxim:
            break
        pastrate.add(v)
    sterse: list[int] = []
    for v, cale in listeaza_versiuni_urgenta(director):
        if v in pastrate:
            continue
        try:
            cale.unlink()
            sterse.append(v)
        except OSError as ex:  # ex. fișier blocat pe Windows; se reîncearcă la următoarea reantrenare
            log.warning("Nu am putut șterge %s: %s", cale.name, ex)
    return sterse


# ------------------------------------------------------------------ modele și evaluare

def _construieste_pipeline_urgenta() -> Pipeline:
    return Pipeline([
        (
            "tfidf",
            TfidfVectorizer(
                preprocessor=normalizeaza_text,
                ngram_range=(1, 2),
                min_df=2,
                max_features=4000,
            ),
        ),
        (
            "clf",
            LogisticRegression(
                max_iter=1000,
                random_state=SEED_IMPLICIT,
                C=2.0,
                # Clasele sunt ușor dezechilibrate (20–30%); ponderarea a crescut ușor F1 macro
                # atât pe split-ul aleator, cât și pe evaluarea grupată.
                class_weight="balanced",
            ),
        ),
    ])


def _construieste_pipeline_timp(rapid: bool) -> Pipeline:
    return Pipeline([
        (
            "pregatire",
            ColumnTransformer(
                [("judet", OneHotEncoder(handle_unknown="ignore", sparse_output=False), ["judet"])],
                remainder="passthrough",
            ),
        ),
        (
            "rf",
            RandomForestRegressor(
                n_estimators=25 if rapid else 80,
                max_depth=10,
                random_state=SEED_IMPLICIT,
                n_jobs=1,
            ),
        ),
    ])


def _evalueaza_urgenta(model: Pipeline, x_test: list[str], y_test: list[str]) -> dict[str, Any]:
    pred = model.predict(x_test)
    f1_clase_vals = f1_score(y_test, pred, labels=NIVELE_URGENTA, average=None, zero_division=0)
    cm = confusion_matrix(y_test, pred, labels=NIVELE_URGENTA)
    return {
        "acuratete": round(float(accuracy_score(y_test, pred)), 4),
        "f1Macro": round(float(f1_score(y_test, pred, average="macro", zero_division=0)), 4),
        "f1PeClase": {clasa: round(float(val), 4) for clasa, val in zip(NIVELE_URGENTA, f1_clase_vals)},
        "etichete": list(NIVELE_URGENTA),
        "matriceConfuzie": cm.tolist(),
    }


def _evalueaza_regresie(y_true: np.ndarray, y_pred: np.ndarray) -> dict[str, float]:
    mae = float(mean_absolute_error(y_true, y_pred))
    rmse = float(math.sqrt(mean_squared_error(y_true, y_pred)))
    r2 = float(r2_score(y_true, y_pred))
    return {"mae": round(mae, 3), "rmse": round(rmse, 3), "r2": round(r2, 4)}


def _perechi_din_grupuri(grupuri: list[dict[str, Any]]) -> set[tuple[int, int]]:
    perechi: set[tuple[int, int]] = set()
    for g in grupuri:
        ids = sorted(g["cereriIds"])
        for i in range(len(ids)):
            for j in range(i + 1, len(ids)):
                perechi.add((ids[i], ids[j]))
    return perechi


def _evalueaza_duplicate(cereri: list[dict], perechi_reale: set[tuple[int, int]]) -> dict[str, Any]:
    # Model complet: DBSCAN spațiu-timp + confirmare cosinus TF-IDF >= 0.5 pe fiecare pereche
    grupuri_ml = detecteaza_duplicate_din_lista(cereri, prag_similaritate=0.5)
    perechi_ml = _perechi_din_grupuri(grupuri_ml)

    # Variantă de bază (baseline): doar apropiere spațiu-timp, fără filtrarea textului (prag 0.0)
    grupuri_base = detecteaza_duplicate_din_lista(cereri, prag_similaritate=0.0)
    perechi_base = _perechi_din_grupuri(grupuri_base)

    def scor(prezise: set[tuple[int, int]]) -> dict[str, float]:
        tp = len(prezise & perechi_reale)
        precizie = tp / len(prezise) if prezise else 0.0
        recall = tp / len(perechi_reale) if perechi_reale else 0.0
        f1 = (2 * precizie * recall / (precizie + recall)) if (precizie + recall) > 0 else 0.0
        return {"precizie": round(precizie, 4), "recall": round(recall, 4), "f1": round(f1, 4)}

    return {
        "versiune": 1,
        "dataAntrenare": datetime.now(timezone.utc).isoformat(),
        "algoritm": "DBSCAN (500 m, 2 h) + cosinus TF-IDF >= 0.5 pe fiecare pereche din grup",
        "model": scor(perechi_ml),
        "baseline": {
            "descriere": "Doar grupare spațiu-timp fără similaritate text",
            **scor(perechi_base),
        },
    }


def _acoperire_interval_timp(model: Pipeline, x_test: pd.DataFrame, y_test: np.ndarray) -> dict[str, Any]:
    """Cât de des cade timpul real în intervalul [P15, P85] returnat de API (aceeași funcție ca la inferență)."""
    pred = predictii_arbori(model, x_test)
    intervale = [interval_din_arbori(rand) for rand in pred]
    in_interval = [mn <= float(y) <= mx for (_, mn, mx), y in zip(intervale, y_test)]
    latimi = [mx - mn for _, mn, mx in intervale]
    return {
        "descriere": (
            f"Interval [P{PERCENTILA_MIN}, P{PERCENTILA_MAX}] al predicțiilor arborilor. Arată dezacordul "
            "dintre arbori, NU este un interval de predicție calibrat: acoperirea empirică (fracțiunea "
            "timpilor reali din setul de test care cad în interval) se compară cu "
            f"{PERCENTILA_MAX - PERCENTILA_MIN}% doar orientativ."
        ),
        "acoperireEmpirica": round(float(np.mean(in_interval)), 4),
        "latimeMedieMinute": round(float(np.mean(latimi)), 1),
    }


# ------------------------------------------------------------------ antrenare completă

def antreneaza_tot(rapid: bool = False, director: Path = ARTIFACTS_DIR) -> dict[str, Any]:
    """
    Antrenează de la zero toate modelele. Resetează linia de versiuni a modelului de urgență:
    scrie urgenta_v1 + split-ul inițial și șterge versiunile v2+ (care depindeau de vechiul split).
    Apelantul trebuie să țină LACAT_ARTEFACTE dacă serviciul rulează în același proces.
    """
    director.mkdir(parents=True, exist_ok=True)
    acum_iso = datetime.now(timezone.utc).isoformat()

    n_stoc = 350 if rapid else 1600
    n_urgenta = 500 if rapid else 2400
    n_timp = 400 if rapid else 1800

    # ---- 1. Stoc (GradientBoostingRegressor vs baseline media pe 7 zile)
    df_stoc = genereaza_date_stoc(n_mostre=n_stoc, seed=SEED_IMPLICIT)
    xs_train, xs_test, ys_train, ys_test = train_test_split(
        df_stoc[CARACTERISTICI_STOC],
        df_stoc["consum_zilnic"].to_numpy(),
        test_size=0.2,
        random_state=SEED_IMPLICIT,
    )
    model_stoc = GradientBoostingRegressor(
        n_estimators=60 if rapid else 200,
        max_depth=3,
        learning_rate=0.08,
        random_state=SEED_IMPLICIT,
    )
    model_stoc.fit(xs_train, ys_train)
    pred_stoc = model_stoc.predict(xs_test)
    baseline_stoc = xs_test["media7"].to_numpy()

    # ---- 2. Urgență din text (TfidfVectorizer + LogisticRegression vs baseline clasa majoritară)
    df_urg_brut = genereaza_date_urgenta(n_total=n_urgenta, seed=SEED_IMPLICIT)
    # Textele identice ar putea ajunge și în train și în test (scurgere): păstrăm o singură apariție
    df_urg = df_urg_brut.drop_duplicates(subset="descriere", keep="first").reset_index(drop=True)
    texte = df_urg["descriere"].tolist()
    etichete = df_urg["nivel"].tolist()

    xu_train, xu_test, yu_train, yu_test = train_test_split(
        texte,
        etichete,
        test_size=0.2,
        stratify=etichete,
        random_state=SEED_IMPLICIT,
    )
    model_urgenta = _construieste_pipeline_urgenta()
    model_urgenta.fit(xu_train, yu_train)
    dummy_urg = DummyClassifier(strategy="most_frequent")
    dummy_urg.fit(np.zeros((len(xu_train), 1)), yu_train)
    pred_base_urg = dummy_urg.predict(np.zeros((len(xu_test), 1)))

    # Evaluare grupată: situațiile de bază din test nu apar deloc la antrenare (generalizare reală
    # la formulări noi, nu doar la combinații noi ale acelorași fraze). Stratificat, ca fiecare
    # nivel să aibă situații în test.
    sgkf = StratifiedGroupKFold(n_splits=5, shuffle=True, random_state=SEED_IMPLICIT)
    idx_tr_g, idx_te_g = next(sgkf.split(texte, etichete, groups=df_urg["situatie"].tolist()))
    model_grupat = _construieste_pipeline_urgenta()
    model_grupat.fit([texte[i] for i in idx_tr_g], [etichete[i] for i in idx_tr_g])
    eval_grupat = _evalueaza_urgenta(model_grupat, [texte[i] for i in idx_te_g], [etichete[i] for i in idx_te_g])

    # ---- 3. Timp rezolvare (Pipeline one-hot județ + RandomForestRegressor vs baseline media globală)
    df_timp = genereaza_date_timp_rezolvare(n_mostre=n_timp, seed=SEED_IMPLICIT)
    xt_train, xt_test, yt_train, yt_test = train_test_split(
        df_timp[CARACTERISTICI_TIMP],
        df_timp["minute_rezolvare"].to_numpy(),
        test_size=0.2,
        random_state=SEED_IMPLICIT,
    )
    model_timp = _construieste_pipeline_timp(rapid)
    model_timp.fit(xt_train, yt_train)
    pred_timp = model_timp.predict(xt_test)
    dummy_timp = DummyRegressor(strategy="mean").fit(np.zeros((len(yt_train), 1)), yt_train)
    pred_base_timp = dummy_timp.predict(np.zeros((len(yt_test), 1)))

    # ---- 4. Duplicate (evaluare pe set simulat etichetat)
    cereri_dup, perechi_dup = genereaza_set_evaluare_duplicate(
        n_grupuri=12 if rapid else 25,
        n_izolate=15 if rapid else 30,
        seed=SEED_IMPLICIT,
    )

    metrici = {
        "generatLa": acum_iso,
        "dateSimulate": True,
        "stoc": {
            "versiune": 1,
            "dataAntrenare": acum_iso,
            "algoritm": "GradientBoostingRegressor",
            "model": _evalueaza_regresie(ys_test, pred_stoc),
            "baseline": {
                "descriere": "Media consumului pe ultimele 7 zile",
                **_evalueaza_regresie(ys_test, baseline_stoc),
            },
        },
        "urgenta": {
            "versiune": 1,
            "dataAntrenare": acum_iso,
            "algoritm": "TfidfVectorizer (1-2 grame) + LogisticRegression",
            "corecturiIncluse": 0,
            "mostreGenerate": len(df_urg_brut),
            "mostreUniceFolosite": len(df_urg),
            "model": _evalueaza_urgenta(model_urgenta, xu_test, yu_test),
            "baseline": {
                "descriere": "Clasa cea mai frecventă (DummyClassifier)",
                "acuratete": round(float(accuracy_score(yu_test, pred_base_urg)), 4),
                "f1Macro": round(float(f1_score(yu_test, pred_base_urg, average="macro", zero_division=0)), 4),
            },
            "evaluareGrupata": {
                "descriere": (
                    "Situații de bază nevăzute la antrenare (StratifiedGroupKFold pe situație, un fold din 5). "
                    "Estimare mai realistă pentru texte noi; calculată o singură dată, pentru v1."
                ),
                "versiuneModel": 1,
                "situatiiTest": int(df_urg["situatie"].iloc[idx_te_g].nunique()),
                "mostreTest": int(len(idx_te_g)),
                "model": eval_grupat,
            },
        },
        "timpRezolvare": {
            "versiune": 1,
            "dataAntrenare": acum_iso,
            "algoritm": "RandomForestRegressor (județ codificat one-hot)",
            "model": _evalueaza_regresie(yt_test, pred_timp),
            "baseline": {
                "descriere": "Timpul mediu de rezolvare",
                **_evalueaza_regresie(yt_test, pred_base_timp),
            },
            "interval": _acoperire_interval_timp(model_timp, xt_test, yt_test),
        },
        "duplicate": _evalueaza_duplicate(cereri_dup, perechi_dup),
    }

    # Ordinea scrierii: modele, apoi split-ul, apoi metricile (fiecare atomic)
    scrie_joblib_atomic(model_stoc, director / NUME_STOC)
    scrie_joblib_atomic(model_timp, director / NUME_TIMP)
    scrie_joblib_atomic(model_urgenta, director / "urgenta_v1.joblib")
    scrie_joblib_atomic(
        {"x_train": xu_train, "y_train": yu_train, "x_test": xu_test, "y_test": yu_test, "ids_corecturi": []},
        director / NUME_SPLIT,
    )
    for v, cale in listeaza_versiuni_urgenta(director):
        if v > 1:
            cale.unlink(missing_ok=True)
    scrie_json_atomic(metrici, director / NUME_METRICI)
    return metrici


# ------------------------------------------------------------------ reantrenare (SPEC 8.6)

def reantreneaza_model_urgenta(
    corecturi: list[Corectura],
    pondere_corecturi: float = 3.0,
    director: Path = ARTIFACTS_DIR,
    versiune_activa: int | None = None,
) -> dict[str, Any]:
    """
    Reantrenează modelul de urgență pe datele simulate + corecturile coordonatorilor (SPEC 8.6).
    Noul model devine activ DOAR dacă F1 macro pe același set de test nu scade față de modelul activ.

    - Corecturile cu id deja inclus în split-ul salvat (sau repetate în aceeași cerere) se ignoră.
      Dacă toate erau deja incluse, răspunsul e acceptat fără versiune nouă (reîncercare idempotentă).
    - Nu antrenează nimic de la zero: dacă lipsesc artefactele ridică ArtefacteLipsaError.
    - Apelantul trebuie să țină LACAT_ARTEFACTE.
    """
    split_path = director / NUME_SPLIT
    metrici_path = director / NUME_METRICI
    versiuni = listeaza_versiuni_urgenta(director)
    if not versiuni or not split_path.exists() or not metrici_path.exists():
        raise ArtefacteLipsaError("Lipsesc artefactele modelului de urgență (model, split sau metrici).")

    disponibile = dict(versiuni)
    if versiune_activa is None or versiune_activa not in disponibile:
        versiune_activa = versiuni[0][0]
    cale_activa = disponibile[versiune_activa]

    split = joblib.load(split_path)
    x_train_baza: list[str] = list(split["x_train"])
    y_train_baza: list[str] = list(split["y_train"])
    x_test: list[str] = list(split["x_test"])
    y_test: list[str] = list(split["y_test"])
    ids_incluse: set[int] = {int(i) for i in split.get("ids_corecturi", [])}

    model_vechi: Pipeline = joblib.load(cale_activa)
    f1_vechi = float(_evalueaza_urgenta(model_vechi, x_test, y_test)["f1Macro"])

    def raspuns(acceptat: bool, versiune: int, f1_nou: float, motiv: str) -> dict[str, Any]:
        return {
            "acceptat": acceptat,
            "versiuneActiva": versiune,
            "f1Vechi": f1_vechi,
            "f1Nou": f1_nou,
            "corecturiPrimite": len(corecturi),
            "motiv": motiv,
        }

    if not corecturi:
        return raspuns(False, versiune_activa, f1_vechi, "Nu există corecturi noi pentru reantrenare.")

    noi: list[Corectura] = []
    vazute: set[int] = set()
    for c in corecturi:
        if c.id is not None:
            if c.id in ids_incluse or c.id in vazute:
                continue
            vazute.add(c.id)
        noi.append(c)
    ignorate = len(corecturi) - len(noi)

    if not noi:
        return raspuns(
            True,
            versiune_activa,
            f1_vechi,
            f"Toate cele {len(corecturi)} corecturi erau deja incluse într-o reantrenare anterioară; "
            f"modelul activ rămâne v{versiune_activa}.",
        )

    x_nou = x_train_baza + [c.descriere for c in noi]
    y_nou = y_train_baza + [c.nivel for c in noi]
    ponderi = np.array([1.0] * len(x_train_baza) + [float(pondere_corecturi)] * len(noi))

    model_nou = _construieste_pipeline_urgenta()
    model_nou.fit(x_nou, y_nou, clf__sample_weight=ponderi)
    eval_nou = _evalueaza_urgenta(model_nou, x_test, y_test)
    f1_nou = float(eval_nou["f1Macro"])
    nota_ignorate = f" {ignorate} corecturi erau deja incluse și au fost ignorate." if ignorate else ""

    if f1_nou < f1_vechi:
        return raspuns(
            False,
            versiune_activa,
            f1_nou,
            f"Modelul nou a fost respins: F1 macro a scăzut de la {f1_vechi:.4f} la {f1_nou:.4f}. "
            f"Se păstrează versiunea v{versiune_activa}.{nota_ignorate}",
        )

    versiune_noua = versiuni[0][0] + 1
    # 1) modelul, 2) split-ul cu corecturile incluse, 3) metricile — fiecare scris atomic.
    # Dacă procesul cade între pași, la pornire se încarcă cel mai nou model valid.
    scrie_joblib_atomic(model_nou, director / f"urgenta_v{versiune_noua}.joblib")
    scrie_joblib_atomic(
        {
            "x_train": x_nou,
            "y_train": y_nou,
            "x_test": x_test,
            "y_test": y_test,
            "ids_corecturi": sorted(ids_incluse | vazute),
        },
        split_path,
    )
    metrici = json.loads(metrici_path.read_text(encoding="utf-8"))
    acum_iso = datetime.now(timezone.utc).isoformat()
    metrici["urgenta"]["versiune"] = versiune_noua
    metrici["urgenta"]["dataAntrenare"] = acum_iso
    metrici["urgenta"]["corecturiIncluse"] = int(metrici["urgenta"].get("corecturiIncluse", 0)) + len(noi)
    metrici["urgenta"]["model"] = eval_nou
    metrici["generatLa"] = acum_iso
    scrie_json_atomic(metrici, metrici_path)

    sterse = curata_versiuni_vechi(director, versiune_noua)
    if sterse:
        log.info("Versiuni vechi ale modelului de urgență șterse: %s", sterse)

    return raspuns(
        True,
        versiune_noua,
        f1_nou,
        f"Modelul de urgență a fost actualizat la v{versiune_noua} (F1 macro: {f1_vechi:.4f} → {f1_nou:.4f}).{nota_ignorate}",
    )


def main() -> None:
    # Consola Windows (cp1252) nu poate afișa diacritice/săgeți: forțăm UTF-8, cu înlocuire la nevoie
    for flux in (sys.stdout, sys.stderr):
        reconfigure = getattr(flux, "reconfigure", None)
        if reconfigure is not None:
            try:
                reconfigure(encoding="utf-8", errors="replace")
            except (OSError, ValueError):
                pass

    parser = argparse.ArgumentParser(description="Antrenează modelele ML ResQ pe date simulate.")
    parser.add_argument("--rapid", action="store_true", help="Antrenare rapidă pe set redus (CI).")
    args = parser.parse_args()
    with LACAT_ARTEFACTE:
        metrici = antreneaza_tot(rapid=args.rapid)
    print(
        f"Antrenare completă! Stoc MAE={metrici['stoc']['model']['mae']} "
        f"(baseline {metrici['stoc']['baseline']['mae']}), "
        f"Urgență F1={metrici['urgenta']['model']['f1Macro']} "
        f"(grupat {metrici['urgenta']['evaluareGrupata']['model']['f1Macro']}), "
        f"Timp R2={metrici['timpRezolvare']['model']['r2']} "
        f"(acoperire interval {metrici['timpRezolvare']['interval']['acoperireEmpirica']}), "
        f"Duplicate F1={metrici['duplicate']['model']['f1']}"
    )


if __name__ == "__main__":
    main()
