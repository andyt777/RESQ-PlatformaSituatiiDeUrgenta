"""Detectarea cererilor duplicate cu DBSCAN spațiu-timp + cosinus TF-IDF (SPEC 8.5)."""

from __future__ import annotations

from datetime import datetime, timezone
from typing import Any

import numpy as np
from sklearn.cluster import DBSCAN
from sklearn.feature_extraction.text import TfidfVectorizer
from sklearn.metrics.pairwise import cosine_similarity

from app.models.text_util import normalizeaza_text


_RAZA_PAMANT_M = 6371000.0

# Cuvinte de legătură românești (fără diacritice, ca după normalizeaza_text) plus câteva
# formule care apar în aproape orice cerere ("avem nevoie", "solicitam", "va rugam").
# Fără ele, două cereri diferite din aceeași zonă par similare doar prin cuvintele comune.
STOPWORDS_RO: frozenset[str] = frozenset("""
a acea aceasta aceea acei aceia acel acela acele acelasi acest acesta aceste acestea acestei acestui
acolo acum ai aici al ale alt alta alte altceva am ar are as asa asta astazi atat atata atatea atatia
au avea avem aveti azi ba bine ca cam cand care careia caror carui cat cata cate cati catre ce cea
cei cel cele celor ceva chiar ci cine cineva cu cum cumva da daca dar de deci deja deoarece departe
desi despre din dintr dintre doar dupa ea ei el ele era eram este esti eu fara fata fi fie fiecare
fiind fost foarte i ia iar ii il imi in inainte inca incat intr intre isi iti la le li lor lui m
ma mai mea mei mele mereu meu mi mie mult multa multe multi ne nevoie nici nimeni nimic niste noi
nostri nostru noua nu numai o ori oricare orice pana pe pentru peste pai poate prin printr putem
rog rugam s sa sai sale sau se si solicitam solicita sunt suntem sub ta tale te ti tine toata toate
tot toti totusi tu tuturor un una unde unei unele unii unor unui unul urgent urgenta va vi voi vom
vor vreo vreun
""".split())


def _ca_utc_naiv(valoare: datetime | str) -> datetime:
    """
    Aduce data la un datetime naiv comparabil. Valorile cu fus orar se convertesc în UTC
    înainte de a renunța la fus (altfel 10:00+02:00 și 10:00Z ar părea simultane).
    Valorile naive (LocalDateTime din Java) se păstrează ca atare: într-un lot, backendul
    trimite toate datele în același fus.
    """
    if isinstance(valoare, str):
        valoare = datetime.fromisoformat(valoare.strip().replace("Z", "+00:00"))
    if valoare.tzinfo is not None:
        valoare = valoare.astimezone(timezone.utc).replace(tzinfo=None)
    return valoare


def matrice_distante_metri(lat: np.ndarray, lon: np.ndarray) -> np.ndarray:
    """Matricea n×n a distanțelor haversine în metri (vectorizat cu numpy)."""
    phi = np.radians(lat)[:, None]
    lam = np.radians(lon)[:, None]
    d_phi = phi - phi.T
    d_lam = lam - lam.T
    a = np.sin(d_phi / 2.0) ** 2 + np.cos(phi) * np.cos(phi.T) * np.sin(d_lam / 2.0) ** 2
    a = np.clip(a, 0.0, 1.0)
    return 2.0 * _RAZA_PAMANT_M * np.arcsin(np.sqrt(a))


def _partitie_in_clici(indici: list[int], adiacenta: np.ndarray, sim: np.ndarray) -> list[list[int]]:
    """
    Împarte un cluster în grupuri în care FIECARE pereche respectă toate constrângerile
    (clici în graful de adiacență). Lacom și determinist: pornește de la perechea cea mai
    similară încă neatribuită, adaugă pe rând cererea cu similaritatea medie cea mai mare
    care e vecină cu TOȚI membrii grupului, apoi repetă pe cererile rămase.
    Cererile care nu pot intra într-un grup valid rămân negrupate (nu se unesc forțat).
    """
    ramase = np.array(sorted(indici), dtype=int)
    grupuri: list[list[int]] = []
    while ramase.size >= 2:
        sub_adj = adiacenta[np.ix_(ramase, ramase)]
        sub_sim = np.where(np.triu(sub_adj, k=1), sim[np.ix_(ramase, ramase)], -np.inf)
        poz = int(np.argmax(sub_sim))  # la egalitate: prima pereche în ordinea indicilor
        i, j = divmod(poz, ramase.size)
        if not np.isfinite(sub_sim[i, j]):
            break

        grup = [int(ramase[i]), int(ramase[j])]
        ramase = np.delete(ramase, [i, j])
        while ramase.size:
            compatibil = adiacenta[np.ix_(ramase, grup)].all(axis=1)
            if not compatibil.any():
                break
            medii = np.where(compatibil, sim[np.ix_(ramase, grup)].mean(axis=1), -np.inf)
            k = int(np.argmax(medii))
            grup.append(int(ramase[k]))
            ramase = np.delete(ramase, k)
        grupuri.append(sorted(grup))
    return grupuri


def detecteaza_duplicate_din_lista(
    cereri: list[dict[str, Any]],
    distanta_maxima_metri: float = 500.0,
    fereastra_ore: float = 2.0,
    prag_similaritate: float = 0.5,
) -> list[dict[str, Any]]:
    """
    1. DBSCAN pe matricea de distanțe spațiu-timp normalizate (eps=1.0 ⇔ ≤ 500 m ȘI ≤ 2 ore)
       găsește clusterele candidate.
    2. În fiecare cluster, două cereri sunt „compatibile” doar dacă AMÂNDOUĂ constrângerile
       spațiu-timp țin pentru perechea lor ȘI cosinusul TF-IDF ≥ prag_similaritate.
    3. Clusterul se împarte în grupuri în care orice pereche e compatibilă (DBSCAN și
       componentele conexe sunt tranzitive: A~B și B~C ar uni A cu C chiar dacă A și C sunt
       la 900 m sau au texte diferite). Grupurile rezultate sunt disjuncte.
    """
    n = len(cereri)
    if n < 2:
        return []

    lat = np.array([float(c["latitudine"]) for c in cereri])
    lon = np.array([float(c["longitudine"]) for c in cereri])
    # Secunde față de o origine fixă, calculate pe datetime naiv (fără fusul local al mașinii)
    origine = datetime(1970, 1, 1)
    secunde = np.array([(_ca_utc_naiv(c["dataCreare"]) - origine).total_seconds() for c in cereri])

    dist_m = matrice_distante_metri(lat, lon)
    delta_h = np.abs(secunde[:, None] - secunde[None, :]) / 3600.0
    matrice = np.maximum(dist_m / distanta_maxima_metri, delta_h / fereastra_ore)
    np.fill_diagonal(matrice, 0.0)
    aproape = matrice <= 1.0

    etichete = DBSCAN(eps=1.0, min_samples=2, metric="precomputed").fit_predict(matrice)
    clustere: dict[int, list[int]] = {}
    for idx, label in enumerate(etichete):
        if label >= 0:
            clustere.setdefault(int(label), []).append(idx)

    if prag_similaritate > 0.0:
        # TF-IDF pe întreg lotul: cuvintele specifice unei situații capătă greutate IDF reală
        toate_textele = [normalizeaza_text(str(c["descriere"])) for c in cereri]
        try:
            matrice_tfidf = TfidfVectorizer(ngram_range=(1, 1), stop_words=list(STOPWORDS_RO)).fit_transform(
                toate_textele
            )
        except ValueError:  # vocabular gol (ex. doar cuvinte de legătură)
            return []
        sim = cosine_similarity(matrice_tfidf)
        adiacenta = aproape & (sim >= prag_similaritate)
    else:
        sim = np.ones((n, n))
        adiacenta = aproape

    grupuri: list[dict[str, Any]] = []
    for indici in clustere.values():
        for grup in _partitie_in_clici(indici, adiacenta, sim):
            if prag_similaritate > 0.0:
                scoruri = [float(sim[a, b]) for pos, a in enumerate(grup) for b in grup[pos + 1:]]
                scor = round(sum(scoruri) / len(scoruri), 4)
            else:
                scor = 1.0
            ids = sorted(int(cereri[i]["id"]) for i in grup)
            grupuri.append({"cereriIds": ids, "scorSimilaritate": scor})

    grupuri.sort(key=lambda g: g["cereriIds"][0])
    return grupuri
