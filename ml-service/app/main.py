"""Serviciul FastAPI de Machine Learning pentru ResQ (SPEC 8)."""

from __future__ import annotations

from contextlib import asynccontextmanager
import json
from pathlib import Path
from typing import Any

from fastapi import FastAPI, HTTPException

from app.models.duplicate import detecteaza_duplicate_din_lista
from app.models.stoc import ModelStoc
from app.models.timp_rezolvare import ModelTimpRezolvare
from app.models.urgenta import ModelUrgenta
from app.schemas import (
    DetectieDuplicateRequest,
    DetectieDuplicateResponse,
    GrupDuplicatRezultat,
    HealthResponse,
    PredictieStocRequest,
    PredictieStocResponse,
    PredictieTimpRequest,
    PredictieTimpResponse,
    PredictieUrgentaRequest,
    PredictieUrgentaResponse,
    ReantrenareUrgentaRequest,
    ReantrenareUrgentaResponse,
)
from training.antreneaza import (
    ARTIFACTS_DIR,
    antreneaza_tot,
    gaseste_ultima_versiune_urgenta,
    reantreneaza_model_urgenta,
)


class StareModele:
    def __init__(self, director: Path = ARTIFACTS_DIR):
        self.director = director
        self.stoc: ModelStoc | None = None
        self.urgenta: ModelUrgenta | None = None
        self.timp: ModelTimpRezolvare | None = None

    def incarca(self) -> None:
        cale_stoc = self.director / "stoc_v1.joblib"
        cale_timp = self.director / "timp_rezolvare_v1.joblib"
        versiune_urg, cale_urg = gaseste_ultima_versiune_urgenta(self.director)

        if not cale_stoc.exists() or not cale_timp.exists() or cale_urg is None:
            antreneaza_tot(rapid=False, director=self.director)
            versiune_urg, cale_urg = gaseste_ultima_versiune_urgenta(self.director)

        assert cale_urg is not None
        self.stoc = ModelStoc(cale_stoc)
        self.urgenta = ModelUrgenta(cale_urg, versiune_urg)
        self.timp = ModelTimpRezolvare(cale_timp)

    def reincarca_urgenta(self) -> None:
        versiune_urg, cale_urg = gaseste_ultima_versiune_urgenta(self.director)
        if cale_urg is not None:
            self.urgenta = ModelUrgenta(cale_urg, versiune_urg)

    @property
    def gata(self) -> bool:
        return self.stoc is not None and self.urgenta is not None and self.timp is not None


stare = StareModele()


@asynccontextmanager
async def lifespan(_app: FastAPI):
    stare.incarca()
    yield


app = FastAPI(
    title="ResQ ML Service",
    version="0.5.0",
    description="Serviciu ML separat (date simulate) pentru prognoză stoc, urgență text, timp rezolvare și duplicate.",
    lifespan=lifespan,
)


def _asigura_incarcat() -> None:
    if not stare.gata:
        stare.incarca()


@app.get("/health", response_model=HealthResponse)
def health() -> HealthResponse:
    _asigura_incarcat()
    return HealthResponse(
        status="ok",
        modeleIncarcate=stare.gata,
        versiuneUrgenta=stare.urgenta.versiune if stare.urgenta else 0,
    )


@app.get("/metrici")
def metrici() -> dict[str, Any]:
    _asigura_incarcat()
    cale = stare.director / "metrici.json"
    if not cale.exists():
        raise HTTPException(status_code=503, detail="Fișierul metrici.json nu este disponibil.")
    return json.loads(cale.read_text(encoding="utf-8"))


@app.post("/predict/stoc", response_model=PredictieStocResponse)
def predict_stoc(cerere: PredictieStocRequest) -> PredictieStocResponse:
    _asigura_incarcat()
    assert stare.stoc is not None
    return PredictieStocResponse(prognoze=stare.stoc.prezice(cerere.stocuri))


@app.post("/predict/urgenta", response_model=PredictieUrgentaResponse)
def predict_urgenta(cerere: PredictieUrgentaRequest) -> PredictieUrgentaResponse:
    _asigura_incarcat()
    assert stare.urgenta is not None
    return stare.urgenta.prezice(cerere.descriere)


@app.post("/predict/timp-rezolvare", response_model=PredictieTimpResponse)
def predict_timp(cerere: PredictieTimpRequest) -> PredictieTimpResponse:
    _asigura_incarcat()
    assert stare.timp is not None
    return stare.timp.prezice(cerere)


@app.post("/detect/duplicate", response_model=DetectieDuplicateResponse)
def detect_duplicate(cerere: DetectieDuplicateRequest) -> DetectieDuplicateResponse:
    intrari = [item.model_dump() for item in cerere.cereri]
    grupuri = detecteaza_duplicate_din_lista(
        intrari,
        distanta_maxima_metri=cerere.distantaMaximaMetri,
        fereastra_ore=cerere.fereastraOre,
        prag_similaritate=cerere.pragSimilaritate,
    )
    return DetectieDuplicateResponse(grupuri=[GrupDuplicatRezultat(**g) for g in grupuri])


@app.post("/retrain/urgenta", response_model=ReantrenareUrgentaResponse)
def retrain_urgenta(cerere: ReantrenareUrgentaRequest) -> ReantrenareUrgentaResponse:
    _asigura_incarcat()
    perechi = [(c.descriere, c.nivelCorectat) for c in cerere.corecturi]
    rezultat = reantreneaza_model_urgenta(
        perechi,
        pondere_corecturi=cerere.pondereCorecturi,
        director=stare.director,
    )
    if rezultat["acceptat"]:
        stare.reincarca_urgenta()
    return ReantrenareUrgentaResponse(**rezultat)
