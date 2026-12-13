"""Încărcarea și inferența modelului de estimare a timpului de rezolvare (SPEC 8.4)."""

from __future__ import annotations

from pathlib import Path

import joblib
import numpy as np
import pandas as pd
from sklearn.ensemble import RandomForestRegressor
from sklearn.pipeline import Pipeline

from app.schemas import PredictieTimpRequest, PredictieTimpResponse

PONDERE_NIVEL = {"CRITIC": 4, "RIDICAT": 3, "MEDIU": 2, "SCAZUT": 1}

# "judet" este codul auto al județului (text). Pipeline-ul îl codifică one-hot cu
# handle_unknown="ignore": codificarea e salvată în model, deci e identică în orice proces
# (spre deosebire de hash(), care depinde de PYTHONHASHSEED), iar un județ nevăzut la
# antrenare primește doar zerouri în loc să cadă pe codul altui județ.
CARACTERISTICI_TIMP = [
    "nivel_pondere",
    "judet",
    "nr_persoane",
    "are_raniti",
    "ora_din_zi",
    "cereri_active",
    "voluntari_disponibili",
]

# Percentilele dispersiei arborilor folosite pentru interval (SPEC 8.4)
PERCENTILA_MIN = 15
PERCENTILA_MAX = 85


def caracteristici_timp(cerere: PredictieTimpRequest) -> pd.DataFrame:
    return pd.DataFrame([{
        "nivel_pondere": PONDERE_NIVEL[cerere.nivelUrgenta],
        "judet": cerere.judetCod.strip().upper(),
        "nr_persoane": cerere.nrPersoane,
        "are_raniti": 1 if cerere.areRaniti else 0,
        "ora_din_zi": cerere.oraDinZi,
        "cereri_active": cerere.cereriActiveJudet,
        "voluntari_disponibili": cerere.voluntariDisponibiliJudet,
    }])[CARACTERISTICI_TIMP]


def predictii_arbori(model: Pipeline, df: pd.DataFrame) -> np.ndarray:
    """Matrice (n_mostre, n_arbori) cu predicția fiecărui arbore din RandomForest."""
    preprocesare = model[:-1]
    padure: RandomForestRegressor = model[-1]
    x = np.asarray(preprocesare.transform(df), dtype=np.float64)
    return np.column_stack([arb.predict(x) for arb in padure.estimators_])


def interval_din_arbori(pred_arbori: np.ndarray) -> tuple[int, int, int]:
    """(estimare, minim, maxim) pentru o singură mostră, din predicțiile arborilor."""
    estimare = max(15, int(round(float(np.mean(pred_arbori)))))
    minim = max(10, int(round(float(np.percentile(pred_arbori, PERCENTILA_MIN)))))
    maxim = max(minim + 5, int(round(float(np.percentile(pred_arbori, PERCENTILA_MAX)))))
    estimare = max(minim, min(maxim, estimare))
    return estimare, minim, maxim


class ModelTimpRezolvare:
    def __init__(self, cale_model: Path):
        model = joblib.load(cale_model)
        if not isinstance(model, Pipeline) or not isinstance(model[-1], RandomForestRegressor):
            raise TypeError(
                f"Artefact incompatibil în {cale_model.name}: se aștepta Pipeline(..., RandomForestRegressor). "
                "Reantrenați modelele (python -m training.antreneaza) sau recreați volumul de artefacte."
            )
        self.model: Pipeline = model

    def prezice(self, cerere: PredictieTimpRequest) -> PredictieTimpResponse:
        pred_arbori = predictii_arbori(self.model, caracteristici_timp(cerere))[0]
        estimare, minim, maxim = interval_din_arbori(pred_arbori)
        return PredictieTimpResponse(minuteEstimate=estimare, interval=(minim, maxim))
