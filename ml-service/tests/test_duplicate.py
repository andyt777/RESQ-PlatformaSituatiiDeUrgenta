"""Teste unitare pentru detectarea duplicatelor (constrângeri pe fiecare pereche, fusuri orare)."""

from __future__ import annotations

from datetime import datetime, timedelta, timezone

import numpy as np

from app.models.duplicate import STOPWORDS_RO, detecteaza_duplicate_din_lista, matrice_distante_metri

TEXT = "Apa a intrat in curte pe strada Dunarii, familie cere apa potabila si conserve."

# ~0.0036 grade latitudine ≈ 400 m
_PAS_400M = 0.0036


def _cerere(id_: int, lat: float, data: str, text: str = TEXT, lon: float = 28.0) -> dict:
    return {"id": id_, "latitudine": lat, "longitudine": lon, "dataCreare": data, "descriere": text}


def test_lant_spatial_nu_uneste_capetele_departate() -> None:
    # A–B și B–C sunt la ~400 m, dar A–C la ~800 m: DBSCAN le-ar lega pe toate trei
    cereri = [
        _cerere(1, 45.0, "2026-12-08T10:00:00"),
        _cerere(2, 45.0 + _PAS_400M, "2026-12-08T10:05:00"),
        _cerere(3, 45.0 + 2 * _PAS_400M, "2026-12-08T10:10:00"),
    ]
    grupuri = detecteaza_duplicate_din_lista(cereri)
    assert len(grupuri) == 1
    assert len(grupuri[0]["cereriIds"]) == 2  # niciun grup nu conține perechea (1, 3)
    assert grupuri[0]["cereriIds"] != [1, 3]


def test_lant_temporal_nu_uneste_capetele_departate() -> None:
    cereri = [
        _cerere(1, 45.0, "2026-12-08T10:00:00"),
        _cerere(2, 45.0, "2026-12-08T11:30:00"),
        _cerere(3, 45.0, "2026-12-08T13:00:00"),  # 3 h după prima
    ]
    for g in detecteaza_duplicate_din_lista(cereri):
        assert g["cereriIds"] != [1, 2, 3]
        assert set(g["cereriIds"]) != {1, 3}


def test_lant_text_nu_uneste_texte_diferite() -> None:
    a = "inundatie strada dunarii apa curte conserve"
    b = "inundatie strada dunarii apa curte paturi igiena sapun"
    c = "paturi igiena sapun sala sport scoala"
    cereri = [_cerere(1, 45.0, "2026-12-08T10:00:00", a), _cerere(2, 45.0, "2026-12-08T10:01:00", b),
              _cerere(3, 45.0, "2026-12-08T10:02:00", c)]
    for g in detecteaza_duplicate_din_lista(cereri, prag_similaritate=0.3):
        assert set(g["cereriIds"]) != {1, 2, 3}


def test_fus_orar_convertit_in_utc_inainte_de_comparare() -> None:
    # 10:00+02:00 = 08:00Z; a doua cerere e la 11:30Z → 3,5 h distanță, deci NU sunt duplicate.
    # (Dacă fusul ar fi ignorat, 10:00 vs 11:30 ar părea la 1,5 h.)
    cereri = [_cerere(1, 45.0, "2026-12-08T10:00:00+02:00"), _cerere(2, 45.0, "2026-12-08T11:30:00Z")]
    assert detecteaza_duplicate_din_lista(cereri) == []

    acelasi_moment = [_cerere(1, 45.0, "2026-12-08T10:00:00+02:00"), _cerere(2, 45.0, "2026-12-08T08:30:00Z")]
    assert detecteaza_duplicate_din_lista(acelasi_moment)[0]["cereriIds"] == [1, 2]


def test_accepta_obiecte_datetime() -> None:
    t0 = datetime(2026, 12, 8, 10, 0, tzinfo=timezone.utc)
    cereri = [_cerere(1, 45.0, t0), _cerere(2, 45.0, t0 + timedelta(minutes=20))]  # type: ignore[arg-type]
    assert detecteaza_duplicate_din_lista(cereri)[0]["cereriIds"] == [1, 2]


def test_matrice_distante_haversine() -> None:
    lat = np.array([45.0, 45.0 + _PAS_400M, 44.4268])
    lon = np.array([28.0, 28.0, 26.1025])
    d = matrice_distante_metri(lat, lon)
    assert d.shape == (3, 3)
    assert np.allclose(np.diag(d), 0.0)
    assert np.allclose(d, d.T)
    assert 390 < d[0, 1] < 410
    assert 150_000 < d[0, 2] < 250_000  # Galați–București în linie dreaptă ≈ 185 km


def test_stopwords_nu_creeaza_duplicate_doar_din_formule_comune() -> None:
    assert {"si", "avem", "nevoie", "pentru"} <= STOPWORDS_RO
    cereri = [
        _cerere(1, 45.0, "2026-12-08T10:00:00", "Avem nevoie urgent de apa potabila pentru familie."),
        _cerere(2, 45.0, "2026-12-08T10:05:00", "Avem nevoie urgent de paturi si sapun pentru copii."),
    ]
    assert detecteaza_duplicate_din_lista(cereri) == []
