"""Încărcarea și inferența modelului de estimare a timpului de rezolvare (SPEC 8.4)."""

from __future__ import annotations

from pathlib import Path

import joblib
import numpy as np
import pandas as pd

from app.schemas import PredictieTimpRequest, PredictieTimpResponse

PONDERE_NIVEL = {"CRITIC": 4, "RIDICAT": 3, "MEDIU": 2, "SCAZUT": 1}
CARACTERISTICI_TIMP = [
    "nivel_pondere",
    "judet_hash",
    "nr_persoane",
    "are_raniti",
    "ora_din_zi",
    "cereri_active",
    "voluntari_disponibili",
]


class ModelTimpRezolvare:
    def __init__(self, cale_model: Path):
        self.model = joblib.load(cale_model)

    def prezice(self, cerere: PredictieTimpRequest) -> PredictieTimpResponse:
        df = pd.DataFrame([{
            "nivel_pondere": PONDERE_NIVEL[cerere.nivelUrgenta],
            "judet_hash": hash(cerere.judetCod.strip().upper()) % 10,
            "nr_persoane": cerere.nrPersoane,
            "are_raniti": 1 if cerere.areRaniti else 0,
            "ora_din_zi": cerere.oraDinZi,
            "cereri_active": cerere.cereriActiveJudet,
            "voluntari_disponibili": cerere.voluntariDisponibiliJudet,
        }])[CARACTERISTICI_TIMP]

        # Dispersia predicțiilor arborilor din RandomForest dă intervalul [min, max] (SPEC 8.4)
        pred_arbori = np.array([float(arb.predict(df.to_numpy())[0]) for arb in self.model.estimators_])
        estimare = max(15, int(round(float(np.mean(pred_arbori)))))
        minim = max(10, int(round(float(np.percentile(pred_arbori, 15)))))
        maxim = max(minim + 5, int(round(float(np.percentile(pred_arbori, 85)))))
        estimare = max(minim, min(maxim, estimare))

        return PredictieTimpResponse(minuteEstimate=estimare, interval=[minim, maxim])
