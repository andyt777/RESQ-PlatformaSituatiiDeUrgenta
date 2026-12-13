"""
Generator determinist de date SIMULATE (seed fix) pentru cele 4 modele ML ale ResQ (SPEC 8).
Toate datele sunt sintetice — nu provin din situații reale.
"""

from __future__ import annotations

from datetime import datetime, timedelta
import math
import random
import re

import numpy as np
import pandas as pd

SEED_IMPLICIT = 42
TIPURI_RESURSA = ["APA", "ALIMENT", "MEDICAMENT", "ARTICOL_IGIENA"]
NIVELE_URGENTA = ["CRITIC", "RIDICAT", "MEDIU", "SCAZUT"]
JUDETE_COMUNE = ["GL", "B", "CJ", "IS", "CT", "TM", "BV", "SB", "VS", "BR"]


# ------------------------------------------------------------------ 1. Stocuri

def _factor_varf(zi_criza: int) -> float:
    """Vârful de consum de după declanșarea urgenței scade exponențial (zi_criza = 1 e prima zi)."""
    if zi_criza < 1:
        return 0.75  # înainte de urgență adăpostul funcționa la regim redus
    return 1.0 + 0.6 * math.exp(-(zi_criza - 1) / 2.5)


def genereaza_date_stoc(n_mostre: int = 1600, seed: int = SEED_IMPLICIT) -> pd.DataFrame:
    """
    Generează consum zilnic simulat pentru ziua prognozată (SPEC 8.2): proporțional cu ocuparea
    curentă, cu vârf după declanșarea urgenței care scade exponențial, efect de zi a săptămânii
    pe fiecare zi din istoric și pe ziua țintă, plus o ocupare care s-a schimbat în ultimele 14 zile.

    Media pe 7 zile (baseline) nu vede: ziua săptămânii a țintei, scăderea vârfului și schimbarea
    ocupării — semnal real pe care modelul îl poate învăța din media3/media7/consum_pe_persoana/ocupare.
    """
    rng = np.random.default_rng(seed)
    rata_pe_persoana = {
        "APA": 2.4,
        "ALIMENT": 1.6,
        "MEDICAMENT": 0.35,
        "ARTICOL_IGIENA": 0.55,
    }
    # Luni..Duminică: în weekend se consumă vizibil mai mult (vizite, familii întregi în adăpost)
    factor_zi = [1.00, 0.95, 0.93, 0.95, 1.02, 1.18, 1.14]

    randuri = []
    for _ in range(n_mostre):
        tip = TIPURI_RESURSA[int(rng.integers(0, len(TIPURI_RESURSA)))]
        ocupare = int(rng.integers(10, 220))
        zi_tinta = int(rng.integers(0, 7))
        zi_criza = int(rng.integers(1, 26))  # ziua de criză a zilei prognozate
        ocupare_start = max(5.0, ocupare * float(rng.uniform(0.6, 1.35)))

        istoric = np.empty(14)
        for k in range(14):
            zile_inapoi = 14 - k  # k = 13 este ieri
            frac = k / 13.0
            ocupare_k = ocupare_start + (ocupare - ocupare_start) * frac
            zi_k = (zi_tinta - zile_inapoi) % 7
            baza_k = ocupare_k * rata_pe_persoana[tip] * _factor_varf(zi_criza - zile_inapoi) * factor_zi[zi_k]
            istoric[k] = max(0.5, float(rng.normal(baza_k, baza_k * 0.12)))

        media3 = float(np.mean(istoric[-3:]))
        media7 = float(np.mean(istoric[-7:]))
        consum_pe_persoana = media7 / max(ocupare, 1)

        # Ținta: consumul real din ziua prognozată
        baza_tinta = ocupare * rata_pe_persoana[tip] * _factor_varf(zi_criza) * factor_zi[zi_tinta]
        tinta = max(0.5, float(rng.normal(baza_tinta, baza_tinta * 0.08)))

        randuri.append({
            "media3": media3,
            "media7": media7,
            "consum_pe_persoana": consum_pe_persoana,
            "ocupare": ocupare,
            "zi_saptamana": zi_tinta,
            "tip_APA": 1 if tip == "APA" else 0,
            "tip_ALIMENT": 1 if tip == "ALIMENT" else 0,
            "tip_MEDICAMENT": 1 if tip == "MEDICAMENT" else 0,
            "tip_ARTICOL_IGIENA": 1 if tip == "ARTICOL_IGIENA" else 0,
            "consum_zilnic": tinta,
        })

    return pd.DataFrame(randuri)


# ------------------------------------------------------------------ 2. Urgență text

_VOCABULAR_URGENTA: dict[str, dict[str, list[str]]] = {
    "CRITIC": {
        "situatii": [
            "persoana inconstienta", "sangereaza abundent", "blocati pe acoperis",
            "apa creste rapid in casa", "incendiu activ langa locuinta", "casa prabusita partial",
            "copil cu dificultati respiratorii severe", "batran prins sub daramaturi",
            "fum dens in bloc si oameni blocati", "inundatie majora nivelul apei trece de un metru",
            "pacient diabetic fara insulina in stare grava", "fractura deschisa si hemoragie",
        ],
        "contexte": [
            "avem nevoie de interventie imediata", "situatie critica pericol de viata",
            "nu putem iesi din locuinta", "va rugam urgent salvare si prim ajutor",
            "drumul este complet blocat de viitura", "fara curent si semnal foarte slab",
        ],
        "nevoi": [
            "trusa de prim ajutor si evacuare", "medicamente de urgenta si interventie",
            "salvare imediata pentru raniti", "prim ajutor si apa potabila",
        ],
    },
    "RIDICAT": {
        "situatii": [
            "apa a intrat in curte si subsol", "familie cu copii mici fara apa potabila",
            "varstnici imobilizati au ramas fara medicamente", "acoperis distrus de furtuna",
            "fara caldura si alimente de doua zile", "persoana cu febra mare si deshidratare",
            "casa izolata de noroi si copaci cazuti", "evacuati temporar fara provizii de baza",
            "alimentarea cu apa intrerupta in tot cartierul", "bebe si bunici fara lapte si apa",
        ],
        "contexte": [
            "situatia se agraveaza spre seara", "suntem patru persoane vulnerabile",
            "nu putem ajunge la magazin", "avem nevoie cat mai repede de provizii",
            "drumul e greu practicabil dar accesibil", "ne temem ca apa va intra in camere",
        ],
        "nevoi": [
            "apa potabila conserve si paracetamol", "trusa medicala apa si paine",
            "alimente neperisabile si medicamente", "apa potabila si pachete alimentare",
        ],
    },
    "MEDIU": {
        "situatii": [
            "avem nevoie de apa potabila si conserve", "stocul de alimente ajunge doar pana maine",
            "grup de vecini ramasi fara paine si apa", "adapost temporar cu nevoie de provizii",
            "lipsa curentului ne-a stricat mancarea din frigider", "drumul spre oras este deviat",
            "avem nevoie de pachete cu alimente pentru trei zile", "fara apa curenta de ieri",
            "provizii reduse dupa ploaia abundenta", "familie cazata la rude cere alimente",
        ],
        "contexte": [
            "nu sunt raniti dar proviziile se termina", "situatia este stabila momentan",
            "putem astepta cateva ore pentru livrare", "suntem in siguranta la adresa indicata",
            "va rugam sa ne includeti in ruta de distributie", "accesul auto este posibil",
        ],
        "nevoi": [
            "conserve paine ambalata si apa", "apa potabila si alimente de baza",
            "pachete cu hrana si apa imbuteliata", "paine conserve si kit de igiena",
        ],
    },
    "SCAZUT": {
        "situatii": [
            "solicitam paturi suplimentare si produse de igiena", "avem nevoie de kit de igiena",
            "cerem paturi curate pentru dormitorul comun", "ne lipsesc articole de igiena personala",
            "sprijin logistic cu paturi si consumabile", "completare rezerve de sapun si servetele",
            "necesar de paturi pentru noapte in sala de sport", "produse de igiena pentru voluntari",
            "haine uscate si paturi pentru persoanele cazate", "reaprovizionare articole de igiena",
        ],
        "contexte": [
            "nu este urgenta medicala", "situatia este sub control",
            "livrarea poate veni in cursul zilei", "nu exista persoane ranite sau in pericol",
            "toata lumea este in siguranta", "doar materiale de confort si igiena",
        ],
        "nevoi": [
            "paturi si kituri de igiena", "produse de igiena personala",
            "paturi groase si articole sanitare", "kit de igiena si cateva sticle de apa",
        ],
    },
}

# Vocabularul e scris fără diacritice; o parte din descrieri primesc forma cu diacritice,
# ca în textele reale (cetățenii scriu în ambele feluri). normalizeaza_text le elimină oricum.
_CU_DIACRITICE = {
    "persoana": "persoană", "inconstienta": "inconștientă", "sangereaza": "sângerează",
    "blocati": "blocați", "acoperis": "acoperiș", "creste": "crește", "langa": "lângă",
    "locuinta": "locuință", "prabusita": "prăbușită", "batran": "bătrân", "daramaturi": "dărâmături",
    "inundatie": "inundație", "situatie": "situație", "critica": "critică", "viata": "viață",
    "iesi": "ieși", "interventie": "intervenție", "imediata": "imediată", "urgenta": "urgență",
    "apa": "apă", "fara": "fără", "pana": "până", "maine": "mâine", "paine": "pâine",
    "varstnici": "vârstnici", "caldura": "căldură", "doua": "două", "paturi": "pături",
    "igiena": "igienă", "sapun": "săpun", "servetele": "șervețele", "solicitam": "solicităm",
    "ranite": "rănite", "raniti": "răniți", "siguranta": "siguranță", "strada": "stradă",
    "scoala": "școala", "ramasi": "rămași", "cateva": "câteva",
}
_CUVANT = re.compile(r"[a-z]+")


def _adauga_diacritice(text: str) -> str:
    return _CUVANT.sub(lambda m: _CU_DIACRITICE.get(m.group(0), m.group(0)), text)


def _adauga_zgomot_text(text: str, rng: random.Random) -> str:
    """Adaugă variație realistă: cu/fără diacritice și mici greșeli de tastare (literă dublată sau omisă)."""
    if rng.random() < 0.5:
        text = _adauga_diacritice(text)
    if rng.random() < 0.15 and len(text) > 12:
        idx = rng.randint(4, len(text) - 5)
        if text[idx].isalpha():
            if rng.random() < 0.5:
                text = text[:idx] + text[idx] + text[idx:]  # literă dublată
            else:
                text = text[:idx] + text[idx + 1:]  # literă omisă
    return text


def genereaza_date_urgenta(n_total: int = 2400, seed: int = SEED_IMPLICIT) -> pd.DataFrame:
    """Generează 2.000–3.000 de descrieri în română pe 4 niveluri de urgență."""
    rng = random.Random(seed)
    distributie = {"CRITIC": 0.22, "RIDICAT": 0.28, "MEDIU": 0.30, "SCAZUT": 0.20}
    locatii = ["pe strada principala", "in satul de langa rau", "la blocul 4", "in zona de nord", "langa scoala", ""]

    randuri = []
    nivele_vecine = {
        "CRITIC": "RIDICAT",
        "RIDICAT": "MEDIU",
        "MEDIU": "RIDICAT",
        "SCAZUT": "MEDIU",
    }
    for nivel, pondere in distributie.items():
        n_clasa = max(20, int(round(n_total * pondere)))
        vocab = _VOCABULAR_URGENTA[nivel]
        for _ in range(n_clasa):
            # 6% din cazuri combină expresii de la niveluri apropiate (ambiguitate realistă în teren)
            vocab_context = _VOCABULAR_URGENTA[nivele_vecine[nivel]] if rng.random() < 0.06 else vocab
            s = rng.choice(vocab_context["situatii"] if rng.random() < 0.04 else vocab["situatii"])
            c = rng.choice(vocab_context["contexte"])
            n = rng.choice(vocab_context["nevoi"])
            loc = rng.choice(locatii)
            sablon = rng.choice([
                f"{s}, {c}. Avem nevoie de {n}.",
                f"{s} {loc}. {c}; solicitam {n}.",
                f"Urgenta {loc}: {s}. Ne trebuie {n}, {c}.",
                f"{c}: {s}. Cerem {n}.",
            ])
            randuri.append({
                "descriere": _adauga_zgomot_text(sablon.strip(), rng),
                "nivel": nivel,
                # Situația de bază: folosită la evaluarea grupată (situații nevăzute la antrenare)
                "situatie": s,
            })

    rng.shuffle(randuri)
    return pd.DataFrame(randuri)


# ------------------------------------------------------------------ 3. Timp rezolvare

def genereaza_date_timp_rezolvare(n_mostre: int = 1800, seed: int = SEED_IMPLICIT) -> pd.DataFrame:
    """Timpul crește cu încărcarea cozii și scade cu nivelul de urgență și numărul de voluntari."""
    rng = np.random.default_rng(seed)
    pondere_nivel = {"CRITIC": 4, "RIDICAT": 3, "MEDIU": 2, "SCAZUT": 1}
    baza_nivel = {"CRITIC": 42.0, "RIDICAT": 85.0, "MEDIU": 150.0, "SCAZUT": 240.0}

    randuri = []
    for _ in range(n_mostre):
        nivel = NIVELE_URGENTA[int(rng.integers(0, len(NIVELE_URGENTA)))]
        judet = JUDETE_COMUNE[int(rng.integers(0, len(JUDETE_COMUNE)))]
        nr_persoane = int(rng.integers(1, 25))
        are_raniti = int(rng.random() < (0.65 if nivel == "CRITIC" else 0.15))
        ora = int(rng.integers(0, 24))
        cereri_active = int(rng.integers(0, 40))
        voluntari_disp = int(rng.integers(0, 15))

        # Noaptea (22..6) deplasările durează ceva mai mult
        factor_noapte = 1.22 if (ora >= 22 or ora < 6) else 1.0
        raport_incarcare = cereri_active / max(voluntari_disp, 1)
        bonus_raniti = -12.0 if are_raniti else 0.0
        factor_judet = 1.12 if judet in ("B", "CJ") else 1.0

        minute = (
            baza_nivel[nivel]
            + raport_incarcare * 11.5
            + nr_persoane * 1.1
            + bonus_raniti
        ) * factor_noapte * factor_judet
        minute = max(15.0, float(minute + rng.normal(0, 14.0)))

        randuri.append({
            "nivel_pondere": pondere_nivel[nivel],
            # Codul județului ca text; modelul îl codifică one-hot (stabil între procese)
            "judet": judet,
            "nr_persoane": nr_persoane,
            "are_raniti": are_raniti,
            "ora_din_zi": ora,
            "cereri_active": cereri_active,
            "voluntari_disponibili": voluntari_disp,
            "minute_rezolvare": round(minute, 1),
        })

    return pd.DataFrame(randuri)


# ------------------------------------------------------------------ 4. Duplicate (set de evaluare)

def genereaza_set_evaluare_duplicate(n_grupuri: int = 25, n_izolate: int = 30, seed: int = SEED_IMPLICIT) -> tuple[list[dict], set[tuple[int, int]]]:
    """
    Generează un set simulat de cereri cu grupuri duplicate cunoscute (în < 500 m și < 2 h,
    descrieri reformulate) și cereri izolate, pentru calculul preciziei și recall-ului.
    """
    rng = random.Random(seed)
    baza_timp = datetime(2026, 12, 8, 10, 0, 0)
    teme_grup = [
        [
            "Apa a intrat in curte pe strada Dunarii, 3 persoane au nevoie urgenta de apa potabila si conserve.",
            "Inundatie pe strada Dunarii, apa in curte, familie de 3 persoane cere apa potabila si conserve.",
            "Strada Dunarii inundata, apa in curte, avem nevoie de apa potabila si conserve pentru 3 persoane.",
        ],
        [
            "Incendiu de vegetatie langa blocul 12, fum dens, batrani blocati au nevoie de prim ajutor.",
            "Fum dens de la incendiu langa blocul 12, persoane in varsta blocate, solicitam prim ajutor.",
        ],
        [
            "Pod rupt la intrarea in satul Pechea, fara apa potabila si paine pentru zece familii.",
            "Satul Pechea izolat dupa ruperea podului, cerem apa potabila si paine pentru familii.",
        ],
        [
            "Acoperis smuls de vant pe strada Garii, familie cu copii mici cere paturi si alimente.",
            "Vantul a smuls acoperisul pe strada Garii, copii mici au nevoie de paturi si alimente.",
        ],
        [
            "Pana majora de curent in cartierul Micro 19, varstnici au nevoie de medicamente si paracetamol.",
            "Cartierul Micro 19 fara curent electric, batrani cer urgent medicamente si paracetamol.",
        ],
    ]

    cereri: list[dict] = []
    perechi_reale: set[tuple[int, int]] = set()
    urm_id = 1

    for i in range(n_grupuri):
        lat_centru = 45.35 + (i % 5) * 0.06 + rng.uniform(-0.005, 0.005)
        lon_centru = 27.85 + (i // 5) * 0.06 + rng.uniform(-0.005, 0.005)
        t_start = baza_timp + timedelta(hours=i * 3)
        variante = teme_grup[i % len(teme_grup)]
        ids_grup: list[int] = []

        for j, text in enumerate(variante):
            # Sub ~250m și sub ~45 minute
            lat = lat_centru + rng.uniform(-0.0012, 0.0012)
            lon = lon_centru + rng.uniform(-0.0015, 0.0015)
            moment = t_start + timedelta(minutes=j * 18 + rng.randint(0, 10))
            cereri.append({
                "id": urm_id,
                "latitudine": lat,
                "longitudine": lon,
                "dataCreare": moment.isoformat(),
                "descriere": text,
            })
            ids_grup.append(urm_id)
            urm_id += 1

        for a_idx in range(len(ids_grup)):
            for b_idx in range(a_idx + 1, len(ids_grup)):
                perechi_reale.add((ids_grup[a_idx], ids_grup[b_idx]))

    # Cereri izolate (fie departe spațial/temporal, fie text complet diferit aproape)
    texte_izolate = [
        "Solicitam kit de igiena si sapun pentru centrul de zi din zona de vest.",
        "Un arbore a cazut pe gard in parcul central, fara raniti, avem nevoie de lanterne.",
        "Scoala gimnaziala solicita paturi suplimentare pentru sala de sport.",
        "Clinica veterinara cere saci cu nisip si folie de protectie.",
    ]
    for k in range(n_izolate):
        if k % 3 == 0 and cereri:
            # Aproape de un grup existent, dar descriere complet diferită (testează filtrarea TF-IDF!)
            ref = cereri[k % len(cereri)]
            lat = ref["latitudine"] + 0.0005
            lon = ref["longitudine"] + 0.0005
            moment = datetime.fromisoformat(ref["dataCreare"]) + timedelta(minutes=15)
        else:
            lat = 45.10 + k * 0.04
            lon = 27.50 + k * 0.03
            moment = baza_timp + timedelta(hours=100 + k * 4)

        cereri.append({
            "id": urm_id,
            "latitudine": lat,
            "longitudine": lon,
            "dataCreare": moment.isoformat(),
            "descriere": texte_izolate[k % len(texte_izolate)],
        })
        urm_id += 1

    return cereri, perechi_reale
