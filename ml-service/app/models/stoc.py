"""Încărcarea și inferența modelului de prognoză a consumului de stoc (SPEC 8.2)."""

from __future__ import annotations

from datetime import datetime
from pathlib import Path

import joblib
import numpy as np
import pandas as pd

from app.schemas import PredictieStocRezultat, StocIntrareItem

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


class ModelStoc:
    def __init__(self, cale_model: Path):
        model = joblib.load(cale_model)
        coloane = list(getattr(model, "feature_names_in_", []))
        if coloane != CARACTERISTICI_STOC:
            raise TypeError(f"Artefact incompatibil în {cale_model.name}: caracteristici {coloane}.")
        self.model = model

    def prezice(self, stocuri: list[StocIntrareItem]) -> list[PredictieStocRezultat]:
        if not stocuri:
            return []

        zi_implicita = datetime.now().weekday()
        randuri = []
        for s in stocuri:
            # Schema garantează exact 14 valori finite >= 0 (ordinea: cea mai veche ... ieri)
            istoric = [float(x) for x in s.istoricIesiri14Zile]
            media3 = float(np.mean(istoric[-3:]))
            media7 = float(np.mean(istoric[-7:]))
            ocupare = int(s.ocupareCurenta)
            tip = s.resursaTip
            randuri.append({
                "media3": media3,
                "media7": media7,
                "consum_pe_persoana": media7 / max(ocupare, 1),
                "ocupare": ocupare,
                "zi_saptamana": s.ziSaptamana if s.ziSaptamana is not None else zi_implicita,
                "tip_APA": 1 if tip == "APA" else 0,
                "tip_ALIMENT": 1 if tip == "ALIMENT" else 0,
                "tip_MEDICAMENT": 1 if tip == "MEDICAMENT" else 0,
                "tip_ARTICOL_IGIENA": 1 if tip == "ARTICOL_IGIENA" else 0,
            })

        df = pd.DataFrame(randuri)[CARACTERISTICI_STOC]
        predictii = self.model.predict(df)

        rezultate: list[PredictieStocRezultat] = []
        for s, consum_brut in zip(stocuri, predictii):
            fara_consum = all(x <= 0 for x in s.istoricIesiri14Zile)
            consum = 0.0 if fara_consum else max(0.0, float(consum_brut))
            # Fără consum prezis nu există o prognoză a epuizării: zileRamase = null (contract 4)
            if consum <= 0.0:
                zile: float | None = None
            elif s.cantitateCurenta <= 0:
                zile = 0.0
            else:
                zile = round(float(s.cantitateCurenta) / consum, 2)
            rezultate.append(
                PredictieStocRezultat(
                    stocId=s.stocId,
                    adapostId=s.adapostId,
                    consumZilnicEstimat=round(consum, 2),
                    zileRamase=zile,
                )
            )
        return rezultate
