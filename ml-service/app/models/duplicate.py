"""Detectarea cererilor duplicate cu DBSCAN spațiu-timp + cosinus TF-IDF (SPEC 8.5)."""

from __future__ import annotations

from datetime import datetime
import math
from typing import Any

import numpy as np
from sklearn.cluster import DBSCAN
from sklearn.feature_extraction.text import TfidfVectorizer
from sklearn.metrics.pairwise import cosine_similarity

from app.models.text_util import normalizeaza_text


_RAZA_PAMANT_M = 6371000.0


def _haversine_metri(lat1: float, lon1: float, lat2: float, lon2: float) -> float:
    d_lat = math.radians(lat2 - lat1)
    d_lon = math.radians(lon2 - lon1)
    a = (
        math.sin(d_lat / 2.0) ** 2
        + math.cos(math.radians(lat1)) * math.cos(math.radians(lat2)) * math.sin(d_lon / 2.0) ** 2
    )
    return 2.0 * _RAZA_PAMANT_M * math.atan2(math.sqrt(a), math.sqrt(max(0.0, 1.0 - a)))


def _parseaza_data(valoare: str) -> datetime:
    curat = valoare.strip().replace("Z", "+00:00")
    return datetime.fromisoformat(curat).replace(tzinfo=None)


def detecteaza_duplicate_din_lista(
    cereri: list[dict[str, Any]],
    distanta_maxima_metri: float = 500.0,
    fereastra_ore: float = 2.0,
    prag_similaritate: float = 0.5,
) -> list[dict[str, Any]]:
    """
    1. DBSCAN pe matricea de distanțe spațiu-timp normalizate (eps=1.0 ⇔ ≤ 500 m ȘI ≤ 2 ore).
    2. În fiecare cluster, confirmă similaritatea textului prin cosinus pe TF-IDF ≥ prag_similaritate.
    """
    n = len(cereri)
    if n < 2:
        return []

    timpi = [_parseaza_data(str(c["dataCreare"])) for c in cereri]
    matrice = np.zeros((n, n), dtype=float)
    for i in range(n):
        for j in range(i + 1, n):
            dist_m = _haversine_metri(
                float(cereri[i]["latitudine"]),
                float(cereri[i]["longitudine"]),
                float(cereri[j]["latitudine"]),
                float(cereri[j]["longitudine"]),
            )
            delta_h = abs((timpi[i] - timpi[j]).total_seconds()) / 3600.0
            d_norm = max(dist_m / distanta_maxima_metri, delta_h / fereastra_ore)
            matrice[i, j] = d_norm
            matrice[j, i] = d_norm

    etichete = DBSCAN(eps=1.0, min_samples=2, metric="precomputed").fit_predict(matrice)

    clustere: dict[int, list[int]] = {}
    for idx, label in enumerate(etichete):
        if label >= 0:
            clustere.setdefault(int(label), []).append(idx)

    # Construim TF-IDF pe întreg lotul (cuvintele specifice unei situații capătă greutate IDF reală)
    toate_textele = [normalizeaza_text(str(c["descriere"])) for c in cereri]
    matrice_tfidf = None
    if prag_similaritate > 0.0:
        try:
            matrice_tfidf = TfidfVectorizer(ngram_range=(1, 1)).fit_transform(toate_textele)
        except ValueError:
            matrice_tfidf = None

    grupuri: list[dict[str, Any]] = []
    for indici in clustere.values():
        if len(indici) < 2:
            continue

        if prag_similaritate <= 0.0:
            grupuri.append({
                "cereriIds": sorted(int(cereri[i]["id"]) for i in indici),
                "scorSimilaritate": 1.0,
            })
            continue

        if matrice_tfidf is None:
            continue

        sim = cosine_similarity(matrice_tfidf[indici])

        # Componente conexe ale perechilor cu similaritate cosinus >= prag_similaritate
        k = len(indici)
        vizitat = [False] * k
        for start in range(k):
            if vizitat[start]:
                continue
            comp: list[int] = []
            stiva = [start]
            vizitat[start] = True
            while stiva:
                u = stiva.pop()
                comp.append(u)
                for v in range(k):
                    if not vizitat[v] and sim[u, v] >= prag_similaritate:
                        vizitat[v] = True
                        stiva.append(v)

            if len(comp) >= 2:
                scoruri = [
                    float(sim[comp[a], comp[b]])
                    for a in range(len(comp))
                    for b in range(a + 1, len(comp))
                ]
                scor_mediu = round(sum(scoruri) / len(scoruri), 4)
                ids = sorted(int(cereri[indici[pos]]["id"]) for pos in comp)
                grupuri.append({"cereriIds": ids, "scorSimilaritate": scor_mediu})

    return grupuri
