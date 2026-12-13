"""Încărcarea și inferența clasificatorului de urgență din text (SPEC 8.3)."""

from __future__ import annotations

from pathlib import Path
from typing import cast

import joblib
import numpy as np
from sklearn.pipeline import Pipeline

from app.schemas import NivelUrgenta, PredictieUrgentaResponse


class ModelUrgenta:
    def __init__(self, cale_model: Path, versiune: int):
        pipeline = joblib.load(cale_model)
        if not isinstance(pipeline, Pipeline) or not {"tfidf", "clf"} <= set(pipeline.named_steps):
            raise TypeError(f"Artefact incompatibil în {cale_model.name}: se aștepta Pipeline(tfidf, clf).")
        # Verificare rapidă: un fișier trunchiat/incompatibil eșuează aici, la pornire, nu la prima cerere
        pipeline.predict_proba(["verificare"])
        self.pipeline: Pipeline = pipeline
        self.versiune = versiune

    def prezice(self, descriere: str, top_k: int = 5) -> PredictieUrgentaResponse:
        probabilitati = self.pipeline.predict_proba([descriere])[0]
        clase = list(self.pipeline.classes_)
        idx_max = int(np.argmax(probabilitati))
        nivel = cast(NivelUrgenta, str(clase[idx_max]))
        incredere = round(float(probabilitati[idx_max]), 4)

        cuvinte_cheie = self._extrage_cuvinte_cheie(descriere, idx_max, top_k)
        return PredictieUrgentaResponse(
            nivelSugerat=nivel,
            incredere=incredere,
            cuvinteCheie=cuvinte_cheie,
        )

    def _extrage_cuvinte_cheie(self, descriere: str, idx_clasa: int, top_k: int) -> list[str]:
        tfidf = self.pipeline.named_steps["tfidf"]
        clf = self.pipeline.named_steps["clf"]
        vec = tfidf.transform([descriere])
        if vec.nnz == 0:
            return []

        termeni = tfidf.get_feature_names_out()
        coef_clasa = clf.coef_[idx_clasa]
        contributii = []
        for col, val in zip(vec.indices, vec.data):
            scor = float(val * coef_clasa[col])
            if scor > 0:
                contributii.append((scor, str(termeni[col])))

        contributii.sort(key=lambda x: x[0], reverse=True)
        return [termen for _, termen in contributii[:top_k]]
