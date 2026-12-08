"""
Antrenează cele 4 modele ML ale ResQ pe date simulate (seed fix), le compară cu modele de bază
simple și salvează artefactele .joblib + artifacts/metrici.json (SPEC 8.1–8.7).

Utilizare:
    python -m training.antreneaza          # set complet (~2400 descrieri)
    python -m training.antreneaza --rapid  # set redus pentru CI rapid
"""

from __future__ import annotations

import argparse
from datetime import datetime, timezone
import json
import math
from pathlib import Path
import re
from typing import Any

import joblib
import numpy as np
from sklearn.dummy import DummyClassifier, DummyRegressor
from sklearn.ensemble import GradientBoostingRegressor, RandomForestRegressor
from sklearn.feature_extraction.text import TfidfVectorizer
from sklearn.linear_model import LogisticRegression
from sklearn.metrics import accuracy_score, confusion_matrix, f1_score, mean_absolute_error, mean_squared_error, r2_score
from sklearn.model_selection import train_test_split
from sklearn.pipeline import Pipeline

from app.models.duplicate import detecteaza_duplicate_din_lista
from app.models.text_util import normalizeaza_text
from training.genereaza_date import (
    NIVELE_URGENTA,
    SEED_IMPLICIT,
    genereaza_date_stoc,
    genereaza_date_timp_rezolvare,
    genereaza_date_urgenta,
    genereaza_set_evaluare_duplicate,
)

ARTIFACTS_DIR = Path(__file__).resolve().parent.parent / "artifacts"
METRICI_PATH = ARTIFACTS_DIR / "metrici.json"
SPLIT_URGENTA_PATH = ARTIFACTS_DIR / "urgenta_split.joblib"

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

CARACTERISTICI_TIMP = [
    "nivel_pondere",
    "judet_hash",
    "nr_persoane",
    "are_raniti",
    "ora_din_zi",
    "cereri_active",
    "voluntari_disponibili",
]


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
    # Model complet: DBSCAN spațiu-timp + confirmare cosinus TF-IDF >= 0.5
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
        "algoritm": "DBSCAN (500 m, 2 h) + cosinus TF-IDF >= 0.5",
        "model": scor(perechi_ml),
        "baseline": {
            "descriere": "Doar grupare spațiu-timp fără similaritate text",
            **scor(perechi_base),
        },
    }


def gaseste_ultima_versiune_urgenta(director: Path = ARTIFACTS_DIR) -> tuple[int, Path | None]:
    """Returnează (versiune, cale) pentru cel mai recent fișier urgenta_v*.joblib."""
    if not director.exists():
        return 0, None
    pattern = re.compile(r"^urgenta_v(\d+)\.joblib$")
    cea_mai_mare = 0
    cale: Path | None = None
    for f in director.iterdir():
        m = pattern.match(f.name)
        if m:
            v = int(m.group(1))
            if v > cea_mai_mare:
                cea_mai_mare = v
                cale = f
    return cea_mai_mare, cale


def antreneaza_tot(rapid: bool = False, director: Path = ARTIFACTS_DIR) -> dict[str, Any]:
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
        n_estimators=40 if rapid else 120,
        max_depth=4,
        learning_rate=0.08,
        random_state=SEED_IMPLICIT,
    )
    model_stoc.fit(xs_train, ys_train)
    pred_stoc = model_stoc.predict(xs_test)
    baseline_stoc = xs_test["media7"].to_numpy()
    joblib.dump(model_stoc, director / "stoc_v1.joblib")

    # ---- 2. Urgență din text (TfidfVectorizer + LogisticRegression vs baseline clasa majoritară)
    df_urg = genereaza_date_urgenta(n_total=n_urgenta, seed=SEED_IMPLICIT)
    xu_train, xu_test, yu_train, yu_test = train_test_split(
        df_urg["descriere"].tolist(),
        df_urg["nivel"].tolist(),
        test_size=0.2,
        stratify=df_urg["nivel"].tolist(),
        random_state=SEED_IMPLICIT,
    )
    model_urgenta = _construieste_pipeline_urgenta()
    model_urgenta.fit(xu_train, yu_train)
    dummy_urg = DummyClassifier(strategy="most_frequent")
    dummy_urg.fit(np.zeros((len(xu_train), 1)), yu_train)
    pred_base_urg = dummy_urg.predict(np.zeros((len(xu_test), 1)))

    # Salvăm versiunea inițială v1 și split-ul de antrenare/test pentru reantrenări viitoare (SPEC 8.6)
    joblib.dump(model_urgenta, director / "urgenta_v1.joblib")
    joblib.dump(
        {"x_train": xu_train, "y_train": yu_train, "x_test": xu_test, "y_test": yu_test},
        director / "urgenta_split.joblib",
    )

    # ---- 3. Timp rezolvare (RandomForestRegressor vs baseline media globală)
    df_timp = genereaza_date_timp_rezolvare(n_mostre=n_timp, seed=SEED_IMPLICIT)
    xt_train, xt_test, yt_train, yt_test = train_test_split(
        df_timp[CARACTERISTICI_TIMP],
        df_timp["minute_rezolvare"].to_numpy(),
        test_size=0.2,
        random_state=SEED_IMPLICIT,
    )
    model_timp = RandomForestRegressor(
        n_estimators=25 if rapid else 80,
        max_depth=10,
        random_state=SEED_IMPLICIT,
        n_jobs=1,
    )
    model_timp.fit(xt_train, yt_train)
    pred_timp = model_timp.predict(xt_test)
    dummy_timp = DummyRegressor(strategy="mean").fit(xt_train, yt_train)
    pred_base_timp = dummy_timp.predict(xt_test)
    joblib.dump(model_timp, director / "timp_rezolvare_v1.joblib")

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
            "model": _evalueaza_urgenta(model_urgenta, xu_test, yu_test),
            "baseline": {
                "descriere": "Clasa cea mai frecventă (DummyClassifier)",
                "acuratete": round(float(accuracy_score(yu_test, pred_base_urg)), 4),
                "f1Macro": round(float(f1_score(yu_test, pred_base_urg, average="macro", zero_division=0)), 4),
            },
        },
        "timpRezolvare": {
            "versiune": 1,
            "dataAntrenare": acum_iso,
            "algoritm": "RandomForestRegressor",
            "model": _evalueaza_regresie(yt_test, pred_timp),
            "baseline": {
                "descriere": "Timpul mediu de rezolvare",
                **_evalueaza_regresie(yt_test, pred_base_timp),
            },
        },
        "duplicate": _evalueaza_duplicate(cereri_dup, perechi_dup),
    }

    (director / "metrici.json").write_text(json.dumps(metrici, indent=2, ensure_ascii=False), encoding="utf-8")
    return metrici


def reantreneaza_model_urgenta(
    corecturi: list[tuple[str, str]],
    pondere_corecturi: float = 3.0,
    director: Path = ARTIFACTS_DIR,
) -> dict[str, Any]:
    """
    Reantrenează modelul de urgență pe datele simulate + corecturile coordonatorilor (SPEC 8.6).
    Înlocuiește modelul activ DOAR dacă F1 macro pe același set de test nu scade.
    """
    split_path = director / "urgenta_split.joblib"
    metrici_path = director / "metrici.json"
    versiune_curenta, cale_veche = gaseste_ultima_versiune_urgenta(director)

    if not split_path.exists() or cale_veche is None or not metrici_path.exists():
        antreneaza_tot(rapid=False, director=director)
        versiune_curenta, cale_veche = gaseste_ultima_versiune_urgenta(director)

    assert cale_veche is not None
    split = joblib.load(split_path)
    x_train_baza: list[str] = list(split["x_train"])
    y_train_baza: list[str] = list(split["y_train"])
    x_test: list[str] = list(split["x_test"])
    y_test: list[str] = list(split["y_test"])

    model_vechi: Pipeline = joblib.load(cale_veche)
    eval_vechi = _evalueaza_urgenta(model_vechi, x_test, y_test)
    f1_vechi = float(eval_vechi["f1Macro"])

    if not corecturi:
        return {
            "acceptat": False,
            "versiuneActiva": versiune_curenta,
            "f1Vechi": f1_vechi,
            "f1Nou": f1_vechi,
            "corecturiPrimite": 0,
            "motiv": "Nu există corecturi noi pentru reantrenare.",
        }

    x_nou = x_train_baza + [desc for desc, _ in corecturi]
    y_nou = y_train_baza + [niv for _, niv in corecturi]
    ponderi = np.array([1.0] * len(x_train_baza) + [float(pondere_corecturi)] * len(corecturi))

    model_nou = _construieste_pipeline_urgenta()
    model_nou.fit(x_nou, y_nou, clf__sample_weight=ponderi)

    eval_nou = _evalueaza_urgenta(model_nou, x_test, y_test)
    f1_nou = float(eval_nou["f1Macro"])

    if f1_nou < f1_vechi:
        return {
            "acceptat": False,
            "versiuneActiva": versiune_curenta,
            "f1Vechi": f1_vechi,
            "f1Nou": f1_nou,
            "corecturiPrimite": len(corecturi),
            "motiv": (
                f"Modelul nou a fost respins: F1 macro a scăzut de la {f1_vechi:.4f} la {f1_nou:.4f}. "
                f"Se păstrează versiunea v{versiune_curenta}."
            ),
        }

    versiune_noua = versiune_curenta + 1
    joblib.dump(model_nou, director / f"urgenta_v{versiune_noua}.joblib")
    # Păstrăm corecturile acceptate și în split-ul de antrenare pentru iterațiile următoare
    joblib.dump(
        {"x_train": x_nou, "y_train": y_nou, "x_test": x_test, "y_test": y_test},
        split_path,
    )

    metrici = json.loads(metrici_path.read_text(encoding="utf-8"))
    acum_iso = datetime.now(timezone.utc).isoformat()
    metrici["urgenta"]["versiune"] = versiune_noua
    metrici["urgenta"]["dataAntrenare"] = acum_iso
    metrici["urgenta"]["corecturiIncluse"] = int(metrici["urgenta"].get("corecturiIncluse", 0)) + len(corecturi)
    metrici["urgenta"]["model"] = eval_nou
    metrici["generatLa"] = acum_iso
    metrici_path.write_text(json.dumps(metrici, indent=2, ensure_ascii=False), encoding="utf-8")

    return {
        "acceptat": True,
        "versiuneActiva": versiune_noua,
        "f1Vechi": f1_vechi,
        "f1Nou": f1_nou,
        "corecturiPrimite": len(corecturi),
        "motiv": f"Modelul de urgență a fost actualizat la v{versiune_noua} (F1 macro: {f1_vechi:.4f} → {f1_nou:.4f}).",
    }


def main() -> None:
    parser = argparse.ArgumentParser(description="Antrenează modelele ML ResQ pe date simulate.")
    parser.add_argument("--rapid", action="store_true", help="Antrenare rapidă pe set redus (CI).")
    args = parser.parse_args()
    metrici = antreneaza_tot(rapid=args.rapid)
    print(
        f"Antrenare completă! Stoc R2={metrici['stoc']['model']['r2']}, "
        f"Urgență F1={metrici['urgenta']['model']['f1Macro']}, "
        f"Timp R2={metrici['timpRezolvare']['model']['r2']}, "
        f"Duplicate F1={metrici['duplicate']['model']['f1']}"
    )


if __name__ == "__main__":
    main()
