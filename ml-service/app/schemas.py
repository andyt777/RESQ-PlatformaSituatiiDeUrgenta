"""Modelele Pydantic de intrare și ieșire pentru serviciul ML ResQ."""

from __future__ import annotations

from datetime import datetime
from typing import Annotated, Literal

from pydantic import BaseModel, ConfigDict, Field

NivelUrgenta = Literal["CRITIC", "RIDICAT", "MEDIU", "SCAZUT"]
TipResursa = Literal["APA", "ALIMENT", "MEDICAMENT", "ARTICOL_IGIENA"]

# Limite de dimensiune (contract 6): protejează serviciul de loturi uriașe.
MAX_STOCURI = 2000
MAX_CERERI_DUPLICATE = 500
MAX_CORECTURI = 5000
ZILE_ISTORIC = 14


class _Intrare(BaseModel):
    """Bază pentru corpurile de cerere: NaN/inf sunt respinse cu 422 (nu ajung în modele)."""

    model_config = ConfigDict(allow_inf_nan=False)


# ---- 1. Prognoza consumului de stoc ----

ValoareIesire = Annotated[float, Field(ge=0)]


class StocIntrareItem(_Intrare):
    stocId: int | None = None
    adapostId: int
    resursaTip: TipResursa
    cantitateCurenta: float = Field(..., ge=0)
    ocupareCurenta: int = Field(0, ge=0, le=100_000)
    istoricIesiri14Zile: list[ValoareIesire] = Field(
        ...,
        min_length=ZILE_ISTORIC,
        max_length=ZILE_ISTORIC,
        description="Exact 14 ieșiri zilnice (cea mai veche prima, ieri ultima), fiecare >= 0.",
    )
    ziSaptamana: int | None = Field(default=None, ge=0, le=6, description="0 = luni ... 6 = duminică")


class PredictieStocRequest(_Intrare):
    stocuri: list[StocIntrareItem] = Field(default_factory=list, max_length=MAX_STOCURI)


class PredictieStocRezultat(BaseModel):
    stocId: int | None = None
    adapostId: int
    consumZilnicEstimat: float
    # null când consumul prezis este <= 0 sau istoricul e doar zerouri: nu există prognoză (contract 4)
    zileRamase: float | None


class PredictieStocResponse(BaseModel):
    prognoze: list[PredictieStocRezultat]


# ---- 2. Clasificarea urgenței din text ----

class PredictieUrgentaRequest(_Intrare):
    descriere: str = Field(..., min_length=1, max_length=2500)


class PredictieUrgentaResponse(BaseModel):
    nivelSugerat: NivelUrgenta
    incredere: float
    cuvinteCheie: list[str]


# ---- 3. Estimarea timpului de rezolvare ----

class PredictieTimpRequest(_Intrare):
    nivelUrgenta: NivelUrgenta
    judetCod: str = Field(..., min_length=1, max_length=4, pattern=r"^\s*[A-Za-z]{1,2}\s*$")
    nrPersoane: int = Field(1, ge=1, le=1000)
    areRaniti: bool = False
    oraDinZi: int = Field(12, ge=0, le=23)
    cereriActiveJudet: int = Field(0, ge=0, le=1_000_000)
    voluntariDisponibiliJudet: int = Field(1, ge=0, le=1_000_000)


class PredictieTimpResponse(BaseModel):
    minuteEstimate: int
    interval: tuple[int, int]


# ---- 4. Detectarea cererilor duplicate ----

class CerereDuplicatItem(_Intrare):
    id: int
    latitudine: float = Field(..., ge=-90, le=90)
    longitudine: float = Field(..., ge=-180, le=180)
    # Acceptă ISO fără fus orar (LocalDateTime.toString() din Java) sau cu fus/Z;
    # valorile cu fus se convertesc în UTC la comparare (vezi app.models.duplicate).
    dataCreare: datetime
    descriere: str = Field(..., max_length=5000)


class DetectieDuplicateRequest(_Intrare):
    cereri: list[CerereDuplicatItem] = Field(default_factory=list, max_length=MAX_CERERI_DUPLICATE)
    distantaMaximaMetri: float = Field(500.0, gt=0, le=50_000)
    fereastraOre: float = Field(2.0, gt=0, le=24 * 14)
    pragSimilaritate: float = Field(0.5, ge=0.0, le=1.0)


class GrupDuplicatRezultat(BaseModel):
    cereriIds: list[int]
    scorSimilaritate: float


class DetectieDuplicateResponse(BaseModel):
    grupuri: list[GrupDuplicatRezultat]


# ---- 5. Reantrenare din corecturile coordonatorilor ----

class CorecturaItem(_Intrare):
    # Id-ul corecturii din backend (contract 3): corecturile cu id deja inclus într-o
    # reantrenare anterioară sunt ignorate; cele fără id se adaugă mereu.
    id: int | None = None
    descriere: str = Field(..., min_length=1, max_length=2500)
    nivelCorectat: NivelUrgenta


class ReantrenareUrgentaRequest(_Intrare):
    corecturi: list[CorecturaItem] = Field(default_factory=list, max_length=MAX_CORECTURI)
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
    status: Literal["ok", "degraded"]
    modeleIncarcate: bool
    versiuneUrgenta: int | None
