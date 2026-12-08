"""Modelele Pydantic de intrare și ieșire pentru serviciul ML ResQ."""

from __future__ import annotations

from typing import Literal
from pydantic import BaseModel, Field

NivelUrgenta = Literal["CRITIC", "RIDICAT", "MEDIU", "SCAZUT"]
TipResursa = Literal["APA", "ALIMENT", "MEDICAMENT", "ARTICOL_IGIENA"]


# ---- 1. Prognoza consumului de stoc ----

class StocIntrareItem(BaseModel):
    stocId: int | None = None
    adapostId: int
    resursaTip: str = Field(..., description="APA, ALIMENT, MEDICAMENT sau ARTICOL_IGIENA")
    cantitateCurenta: float = Field(..., ge=0)
    ocupareCurenta: int = Field(0, ge=0)
    istoricIesiri14Zile: list[float] = Field(default_factory=list)
    ziSaptamana: int | None = Field(default=None, ge=0, le=6)


class PredictieStocRequest(BaseModel):
    stocuri: list[StocIntrareItem] = Field(default_factory=list)


class PredictieStocRezultat(BaseModel):
    stocId: int | None = None
    adapostId: int
    consumZilnicEstimat: float
    zileRamase: float


class PredictieStocResponse(BaseModel):
    prognoze: list[PredictieStocRezultat]


# ---- 2. Clasificarea urgenței din text ----

class PredictieUrgentaRequest(BaseModel):
    descriere: str = Field(..., min_length=1, max_length=2500)


class PredictieUrgentaResponse(BaseModel):
    nivelSugerat: NivelUrgenta
    incredere: float
    cuvinteCheie: list[str]


# ---- 3. Estimarea timpului de rezolvare ----

class PredictieTimpRequest(BaseModel):
    nivelUrgenta: NivelUrgenta
    judetCod: str = Field(..., min_length=1, max_length=4)
    nrPersoane: int = Field(1, ge=1)
    areRaniti: bool = False
    oraDinZi: int = Field(12, ge=0, le=23)
    cereriActiveJudet: int = Field(0, ge=0)
    voluntariDisponibiliJudet: int = Field(1, ge=0)


class PredictieTimpResponse(BaseModel):
    minuteEstimate: int
    interval: list[int]


# ---- 4. Detectarea cererilor duplicate ----

class CerereDuplicatItem(BaseModel):
    id: int
    latitudine: float
    longitudine: float
    dataCreare: str
    descriere: str


class DetectieDuplicateRequest(BaseModel):
    cereri: list[CerereDuplicatItem] = Field(default_factory=list)
    distantaMaximaMetri: float = Field(500.0, gt=0)
    fereastraOre: float = Field(2.0, gt=0)
    pragSimilaritate: float = Field(0.5, ge=0.0, le=1.0)


class GrupDuplicatRezultat(BaseModel):
    cereriIds: list[int]
    scorSimilaritate: float


class DetectieDuplicateResponse(BaseModel):
    grupuri: list[GrupDuplicatRezultat]


# ---- 5. Reantrenare din corecturile coordonatorilor ----

class CorecturaItem(BaseModel):
    descriere: str = Field(..., min_length=1, max_length=2500)
    nivelCorectat: NivelUrgenta


class ReantrenareUrgentaRequest(BaseModel):
    corecturi: list[CorecturaItem] = Field(default_factory=list)
    pondereCorecturi: float = Field(3.0, ge=1.0, le=20.0)


class ReantrenareUrgentaResponse(BaseModel):
    acceptat: bool
    versiuneActiva: int
    f1Vechi: float
    f1Nou: float
    corecturiPrimite: int
    motiv: str


# ---- 6. Sănătate serviciu ----

class HealthResponse(BaseModel):
    status: str
    modeleIncarcate: bool
    versiuneUrgenta: int
