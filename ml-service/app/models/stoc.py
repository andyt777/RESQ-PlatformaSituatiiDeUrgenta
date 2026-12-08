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
        self.model = joblib.load(cale_model)

    def prezice(self, stocuri: list[StocIntrareItem]) -> list[PredictieStocRezultat]:
        if not stocuri:
            return []

        zi_implicita = datetime.now().weekday()
        randuri = []
        for s in stocuri:
            istoric = [max(0.0, float(x)) for x in s.istoricIesiri14Zile]
            media3 = float(np.mean(istoric[-3:])) if istoric else 0.0
            media7 = float(np.mean(istoric[-7:])) if istoric else 0.0
            ocupare = max(0, int(s.ocupareCurenta))
            tip = s.resursaTip.strip().upper()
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
            consum = max(0.1, float(consum_brut))
            zile = 0.0 if s.cantitateCurenta <= 0 else float(s.cantitateCurenta) / consum
            rezultate.append(
                PredictieStocRezultat(
                    stocId=s.stocId,
                    adapostId=s.adapostId,
                    consumZilnicEstimat=round(consum, 2),
                    zileRamase=round(zile, 2),
                )
            )
        return rezultate
