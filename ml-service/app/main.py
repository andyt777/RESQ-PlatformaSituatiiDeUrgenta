"""Serviciul FastAPI de Machine Learning pentru ResQ (SPEC 8)."""

from __future__ import annotations

from contextlib import asynccontextmanager
import hmac
import json
import logging
import os
from pathlib import Path
from typing import Any, AsyncIterator, TypeVar

from fastapi import APIRouter, Depends, FastAPI, Header, HTTPException, Request, status
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse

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
    LACAT_ARTEFACTE,
    NUME_STOC,
    NUME_TIMP,
    ArtefacteLipsaError,
    Corectura,
    antreneaza_tot,
    listeaza_versiuni_urgenta,
    reantreneaza_model_urgenta,
)

log = logging.getLogger("resq.ml")

ANTET_TOKEN = "X-Internal-Token"
T = TypeVar("T")


def _env_bool(nume: str) -> bool:
    return os.environ.get(nume, "").strip().lower() in ("1", "true", "yes", "da")


def _versiune_fixata() -> int | None:
    """ML_URGENTA_VERSIUNE fixează versiunea modelului de urgență încărcată la pornire (rollback)."""
    brut = os.environ.get("ML_URGENTA_VERSIUNE", "").strip()
    if not brut:
        return None
    try:
        valoare = int(brut)
    except ValueError:
        log.error("ML_URGENTA_VERSIUNE=%r nu este un număr întreg; se ignoră.", brut)
        return None
    return valoare if valoare >= 1 else None


# ------------------------------------------------------------------ starea modelelor

class StareModele:
    """Modelele încărcate în memorie. Un model care nu s-a putut încărca rămâne None (→ 503)."""

    def __init__(self, director: Path = ARTIFACTS_DIR):
        self.director = director
        self.stoc: ModelStoc | None = None
        self.urgenta: ModelUrgenta | None = None
        self.timp: ModelTimpRezolvare | None = None
        self.erori: list[str] = []

    def _artefacte_absente(self) -> bool:
        return (
            not (self.director / NUME_STOC).exists()
            and not (self.director / NUME_TIMP).exists()
            and not listeaza_versiuni_urgenta(self.director)
        )

    def incarca(self, antreneaza_daca_lipsesc: bool = True) -> None:
        """
        Încarcă toate modelele (doar la pornire, niciodată într-o cerere). Dacă directorul nu
        conține niciun artefact (ex. rulare locală fără antrenare prealabilă), antrenează o dată.
        Dacă lipsesc doar unele artefacte, NU reantrenează (ar suprascrie versiunile de urgență
        reantrenate): serviciul pornește „degraded” și endpoint-urile afectate răspund 503.
        """
        self.erori = []
        if antreneaza_daca_lipsesc and self._artefacte_absente():
            log.warning("Nu există artefacte în %s; se antrenează modelele la pornire.", self.director)
            try:
                with LACAT_ARTEFACTE:
                    antreneaza_tot(rapid=False, director=self.director)
            except Exception as ex:  # noqa: BLE001 - serviciul trebuie să pornească și degradat
                log.exception("Antrenarea la pornire a eșuat")
                self.erori.append(f"antrenare: {ex}")

        self.stoc = self._incarca_model("stoc", lambda: ModelStoc(self.director / NUME_STOC))
        self.timp = self._incarca_model("timp", lambda: ModelTimpRezolvare(self.director / NUME_TIMP))
        self.urgenta = self._incarca_urgenta()

    def _incarca_model(self, nume: str, fabrica: Any) -> Any:
        try:
            return fabrica()
        except Exception as ex:  # noqa: BLE001 - un artefact stricat nu oprește celelalte modele
            log.error("Modelul %s nu s-a putut încărca: %s", nume, ex)
            self.erori.append(f"{nume}: {ex}")
            return None

    def _incarca_urgenta(self) -> ModelUrgenta | None:
        versiuni = listeaza_versiuni_urgenta(self.director)
        if not versiuni:
            self.erori.append("urgenta: nu există niciun fișier urgenta_v*.joblib")
            return None

        fixata = _versiune_fixata()
        if fixata is not None:
            disponibile = dict(versiuni)
            if fixata in disponibile:
                # Versiunea fixată se încearcă prima; la eșec se cade pe celelalte, descrescător
                versiuni = [(fixata, disponibile[fixata])] + [v for v in versiuni if v[0] != fixata]
            else:
                self.erori.append(f"urgenta: versiunea fixată v{fixata} (ML_URGENTA_VERSIUNE) nu există")

        for versiune, cale in versiuni:
            try:
                return ModelUrgenta(cale, versiune)
            except Exception as ex:  # noqa: BLE001 - încercăm versiunea anterioară
                log.error("Modelul de urgență v%d nu s-a putut încărca: %s", versiune, ex)
                self.erori.append(f"urgenta v{versiune}: {ex}")
        return None

    def incarca_urgenta_versiune(self, versiune: int) -> None:
        """După o reantrenare acceptată: încarcă exact versiunea scrisă (ridică excepție la eșec)."""
        self.urgenta = ModelUrgenta(self.director / f"urgenta_v{versiune}.joblib", versiune)

    @property
    def gata(self) -> bool:
        return self.stoc is not None and self.urgenta is not None and self.timp is not None


stare = StareModele()


# ------------------------------------------------------------------ autentificare internă (contract 1)

def verifica_token_intern(x_internal_token: str | None = Header(default=None, alias=ANTET_TOKEN)) -> None:
    """Dacă ML_INTERNAL_TOKEN e setat, cere antetul X-Internal-Token identic (comparare în timp constant)."""
    asteptat = os.environ.get("ML_INTERNAL_TOKEN", "")
    if not asteptat:
        return
    primit = x_internal_token or ""
    if not hmac.compare_digest(primit.encode("utf-8"), asteptat.encode("utf-8")):
        raise HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail="Token intern lipsă sau invalid.")


@asynccontextmanager
async def lifespan(_app: FastAPI) -> AsyncIterator[None]:
    if not os.environ.get("ML_INTERNAL_TOKEN"):
        log.warning("ML_INTERNAL_TOKEN nu este setat: endpoint-urile ML sunt accesibile fără autentificare.")
    stare.incarca()
    if stare.erori:
        log.warning("Serviciul ML pornește degradat: %s", "; ".join(stare.erori))
    yield


_docs = _env_bool("ML_ENABLE_DOCS")
app = FastAPI(
    title="ResQ ML Service",
    version="0.6.0",
    description="Serviciu ML separat (date simulate) pentru prognoză stoc, urgență text, timp rezolvare și duplicate.",
    lifespan=lifespan,
    docs_url="/docs" if _docs else None,
    redoc_url="/redoc" if _docs else None,
    openapi_url="/openapi.json" if _docs else None,
)


@app.middleware("http")
async def corelare_cereri(request: Request, call_next: Any) -> Any:
    """Propagă X-Correlation-Id (frontend -> backend -> ML) în răspuns și loguri (Etapa 7)."""
    cid = request.headers.get("X-Correlation-Id", "")
    response = await call_next(request)
    if cid:
        response.headers["X-Correlation-Id"] = cid[:64]
    return response



@app.exception_handler(RequestValidationError)
async def eroare_validare(_request: Request, exc: RequestValidationError) -> JSONResponse:
    """
    422 fără câmpurile "input"/"ctx": handler-ul implicit le include, iar o valoare NaN/inf
    trimisă de client nu se poate serializa în JSON (ar deveni 500). În plus, nu reflectăm
    înapoi conținutul cererii (descrieri ale cetățenilor) în răspunsuri și loguri.
    """
    erori = [{"loc": list(e.get("loc", ())), "msg": e.get("msg", ""), "type": e.get("type", "")} for e in exc.errors()]
    return JSONResponse(status_code=status.HTTP_422_UNPROCESSABLE_ENTITY, content={"detail": erori})


protejat = APIRouter(dependencies=[Depends(verifica_token_intern)])


def _model_sau_503(model: T | None, nume: str) -> T:
    if model is None:
        raise HTTPException(status_code=status.HTTP_503_SERVICE_UNAVAILABLE, detail=f"Modelul {nume} nu este încărcat.")
    return model


@app.get("/health", response_model=HealthResponse)
def health() -> HealthResponse:
    """Public (fără token): folosit de healthcheck-ul Docker și de backend."""
    return HealthResponse(
        status="ok" if stare.gata and not stare.erori else "degraded",
        modeleIncarcate=stare.gata,
        versiuneUrgenta=stare.urgenta.versiune if stare.urgenta else None,
    )


@protejat.get("/metrici")
def metrici() -> dict[str, Any]:
    cale = stare.director / "metrici.json"
    try:
        return json.loads(cale.read_text(encoding="utf-8"))
    except (OSError, ValueError):
        raise HTTPException(status_code=503, detail="Fișierul metrici.json nu este disponibil.") from None


@protejat.post("/predict/stoc", response_model=PredictieStocResponse)
def predict_stoc(cerere: PredictieStocRequest) -> PredictieStocResponse:
    model = _model_sau_503(stare.stoc, "de prognoză a stocului")
    return PredictieStocResponse(prognoze=model.prezice(cerere.stocuri))


@protejat.post("/predict/urgenta", response_model=PredictieUrgentaResponse)
def predict_urgenta(cerere: PredictieUrgentaRequest) -> PredictieUrgentaResponse:
    model = _model_sau_503(stare.urgenta, "de urgență")
    return model.prezice(cerere.descriere)


@protejat.post("/predict/timp-rezolvare", response_model=PredictieTimpResponse)
def predict_timp(cerere: PredictieTimpRequest) -> PredictieTimpResponse:
    model = _model_sau_503(stare.timp, "de timp de rezolvare")
    return model.prezice(cerere)


@protejat.post("/detect/duplicate", response_model=DetectieDuplicateResponse)
def detect_duplicate(cerere: DetectieDuplicateRequest) -> DetectieDuplicateResponse:
    intrari = [item.model_dump() for item in cerere.cereri]
    grupuri = detecteaza_duplicate_din_lista(
        intrari,
        distanta_maxima_metri=cerere.distantaMaximaMetri,
        fereastra_ore=cerere.fereastraOre,
        prag_similaritate=cerere.pragSimilaritate,
    )
    return DetectieDuplicateResponse(grupuri=[GrupDuplicatRezultat(**g) for g in grupuri])


@protejat.post("/retrain/urgenta", response_model=ReantrenareUrgentaResponse)
def retrain_urgenta(cerere: ReantrenareUrgentaRequest) -> ReantrenareUrgentaResponse:
    # Endpoint sincron → rulează în threadpool; o singură reantrenare odată, restul primesc 409
    if not LACAT_ARTEFACTE.acquire(blocking=False):
        raise HTTPException(status_code=status.HTTP_409_CONFLICT, detail="Reantrenare în curs. Încearcă din nou mai târziu.")
    try:
        activ = stare.urgenta
        corecturi = [Corectura(c.id, c.descriere, c.nivelCorectat) for c in cerere.corecturi]
        try:
            rezultat = reantreneaza_model_urgenta(
                corecturi,
                pondere_corecturi=cerere.pondereCorecturi,
                director=stare.director,
                versiune_activa=activ.versiune if activ else None,
            )
        except ArtefacteLipsaError as ex:
            raise HTTPException(status_code=status.HTTP_503_SERVICE_UNAVAILABLE, detail=str(ex)) from None

        versiune = int(rezultat["versiuneActiva"])
        if rezultat["acceptat"] and (activ is None or activ.versiune != versiune):
            try:
                # Încărcăm exact versiunea scrisă acum, încă sub lacăt (fără curse între reantrenări)
                stare.incarca_urgenta_versiune(versiune)
            except Exception:  # noqa: BLE001
                log.exception("Modelul de urgență v%d a fost salvat, dar nu s-a putut încărca", versiune)
                stare.erori.append(f"urgenta v{versiune}: încărcarea după reantrenare a eșuat")
                raise HTTPException(
                    status_code=status.HTTP_500_INTERNAL_SERVER_ERROR,
                    detail=f"Modelul v{versiune} a fost salvat, dar nu s-a putut încărca; rămâne activă versiunea anterioară.",
                ) from None
        return ReantrenareUrgentaResponse(**rezultat)
    finally:
        LACAT_ARTEFACTE.release()


app.include_router(protejat)
