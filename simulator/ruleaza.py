#!/usr/bin/env python3
"""
Simulator de scenarii ResQ pentru demonstrații live (SPEC 11).

Trimite cereri reale prin API-ul backendului (profilul `demo`, fără captcha și fără limită
de rată), generează ~10% duplicate intenționate (aceeași zonă, descriere reformulată) și, cu
`--voluntari`, simulează pornirea și finalizarea misiunilor create de simulator, cu codul
corect de confirmare.

Exemplu:
    python simulator/ruleaza.py --scenariu inundatie --judet GL --durata 10 --rata 6 --voluntari --seed 42

Variabile de mediu opționale:
    RESQ_SIM_PAROLA_VOLUNTARI  parola conturilor de voluntar de test (implicit parola din datele demo)
"""

from __future__ import annotations

import argparse
import json
import math
import os
from pathlib import Path
import random
import re
import sys
import threading
import time
from typing import Any
import unicodedata

import requests
import yaml

SCENARII_DIR = Path(__file__).resolve().parent / "scenarii"

EMAILURI_VOLUNTARI = [
    "voluntar@resq.ro",
    "voluntar2@resq.ro",
    "voluntar3@resq.ro",
    "voluntar4@resq.ro",
    "voluntar5@resq.ro",
    "voluntar6@resq.ro",
    "voluntar7@resq.ro",
]
# Parola publică a conturilor de test din profilul dev/demo (DataInitializer.PAROLA_VOLUNTAR)
PAROLA_VOLUNTARI_IMPLICITA = "Volunt123!"
EMAIL_COORDONATOR_IMPLICIT = "coordonator@resq.ro"
PAROLA_COORDONATOR_IMPLICITA = "Coord123!"

TIP_INCIDENT_SCENARIU: dict[str, str] = {
    "inundatie": "INUNDATIE",
    "cutremur": "CUTREMUR",
    "incendiu": "INCENDIU",
}

# Centrele aproximative ale județelor (reședința de județ), pentru cererile generate.
# Fișierul scenariului poate suprascrie un județ prin cheia `centre_judete`.
CENTRE_JUDETE: dict[str, tuple[float, float]] = {
    "AB": (46.0667, 23.5833), "AR": (46.1866, 21.3123), "AG": (44.8565, 24.8692), "BC": (46.5670, 26.9146),
    "BH": (47.0465, 21.9189), "BN": (47.1357, 24.4900), "BT": (47.7486, 26.6694), "BV": (45.6427, 25.5887),
    "BR": (45.2692, 27.9575), "B": (44.4268, 26.1025), "BZ": (45.1500, 26.8333), "CS": (45.3008, 21.8892),
    "CL": (44.2000, 27.3333), "CJ": (46.7712, 23.6236), "CT": (44.1598, 28.6348), "CV": (45.8636, 25.7875),
    "DB": (44.9254, 25.4567), "DJ": (44.3302, 23.7949), "GL": (45.4353, 28.0080), "GR": (43.9037, 25.9699),
    "GJ": (45.0379, 23.2747), "HR": (46.3594, 25.8018), "HD": (45.8833, 22.9000), "IL": (44.5667, 27.3667),
    "IS": (47.1585, 27.6014), "IF": (44.5667, 25.9500), "MM": (47.6567, 23.5850), "MH": (44.6369, 22.6597),
    "MS": (46.5425, 24.5575), "NT": (46.9275, 26.3708), "OT": (44.4300, 24.3700), "PH": (44.9400, 26.0200),
    "SM": (47.7900, 22.8900), "SJ": (47.1800, 23.0600), "SB": (45.7983, 24.1256), "SV": (47.6514, 26.2556),
    "TR": (43.9700, 25.3300), "TM": (45.7489, 21.2087), "TL": (45.1700, 28.8000), "VS": (46.6400, 27.7300),
    "VL": (45.1000, 24.3667), "VN": (45.7000, 27.1833),
}
JUDET_REZERVA = "GL"

# Un duplicat e de obicei reformulat (alt cetățean sau aceeași persoană, alte cuvinte);
# uneori aceeași persoană retrimite exact textul.
PROBABILITATE_DUPLICAT = 0.10
PROBABILITATE_DUPLICAT_IDENTIC = 0.15
PREFIXE_REFORMULARE = [
    "Revin cu cererea: ",
    "Vecinul a anunțat deja, dar repetăm: ",
    "Încă o dată, ",
    "Sunăm pentru aceeași problemă: ",
    "",
]

# Sondă nedistructivă pentru profilul demo: un județ inexistent face backend-ul să respingă
# cererea DUPĂ verificarea captcha și ÎNAINTE de a salva ceva.
JUDET_SONDA = "ZZ"


def incarca_scenariu(nume: str) -> dict[str, Any]:
    cale = SCENARII_DIR / f"{nume}.yaml"
    if not cale.exists():
        disponibile = ", ".join(p.stem for p in sorted(SCENARII_DIR.glob("*.yaml")))
        raise SystemExit(f"Scenariu necunoscut: '{nume}'. Scenarii disponibile: {disponibile}")
    with cale.open("r", encoding="utf-8") as f:
        return yaml.safe_load(f)


def alege_ponderat(distributie: dict[str, float], rng: random.Random) -> str:
    chei = list(distributie.keys())
    ponderi = [float(distributie[k]) for k in chei]
    return rng.choices(chei, weights=ponderi, k=1)[0]


def coordonate_in_raza(lat: float, lon: float, raza_km: float, rng: random.Random) -> tuple[float, float]:
    unghi = rng.uniform(0, 2 * math.pi)
    dist_km = raza_km * math.sqrt(rng.random())
    d_lat = (dist_km / 111.0) * math.cos(unghi)
    d_lon = (dist_km / (111.0 * max(0.2, math.cos(math.radians(lat))))) * math.sin(unghi)
    return round(lat + d_lat, 5), round(lon + d_lon, 5)


def _fara_diacritice(text: str) -> str:
    return "".join(ch for ch in unicodedata.normalize("NFD", text) if unicodedata.category(ch) != "Mn")


def reformuleaza(text: str, rng: random.Random) -> str:
    """Reformulare simplă: altă ordine a propozițiilor, alt început, uneori fără diacritice."""
    parti = [p.strip() for p in re.split(r"[,.;:!]", text) if p.strip()]
    if len(parti) >= 2:
        rng.shuffle(parti)
    # Părțile mutate în interiorul propoziției încep cu literă mică (numele proprii apar rar la început)
    corp = ", ".join(parti[:1] + [p[0].lower() + p[1:] for p in parti[1:]])
    prefix = rng.choice(PREFIXE_REFORMULARE)
    rezultat = f"{prefix}{corp[0].lower()}{corp[1:]}." if prefix else f"{corp[0].upper()}{corp[1:]}."
    if rng.random() < 0.5:
        rezultat = _fara_diacritice(rezultat)
    return rezultat


class SimulatorResq:
    def __init__(
        self,
        base_url: str,
        scenariu: dict[str, Any],
        judet: str,
        durata_min: float,
        rata_pe_min: float,
        simuleaza_voluntari: bool,
        seed: int | None,
        nume_scenariu: str = "inundatie",
        creeaza_incident: bool = True,
    ):
        self.api = base_url.rstrip("/") + "/api"
        self.scenariu = scenariu
        self.nume_scenariu = nume_scenariu
        self.creeaza_incident = creeaza_incident
        self.judet = judet.strip().upper()
        self.durata_sec = max(1.0, durata_min * 60.0)
        self.rata_pe_min = max(0.5, rata_pe_min)
        self.simuleaza_voluntari = simuleaza_voluntari
        # Generatoare separate: firul voluntarilor nu consumă numere din șirul cererilor,
        # deci cererile rămân identice la același --seed, cu sau fără --voluntari.
        self.rng = random.Random(seed)
        self.rng_voluntari = random.Random(None if seed is None else seed + 1)
        self.parola_voluntari = os.environ.get("RESQ_SIM_PAROLA_VOLUNTARI", PAROLA_VOLUNTARI_IMPLICITA)
        self.email_coordonator = os.environ.get("RESQ_SIM_EMAIL_COORDONATOR", EMAIL_COORDONATOR_IMPLICIT)
        self.parola_coordonator = os.environ.get("RESQ_SIM_PAROLA_COORDONATOR", PAROLA_COORDONATOR_IMPLICITA)
        self.incident_id: int | None = None

        self.resurse_dupa_nume: dict[str, int] = {}
        self.toate_resursele: list[int] = []
        self.coduri_confirmare: dict[str, str] = {}  # codUrmarire -> codConfirmare (doar cererile simulatorului)
        self.ultimele_cereri: list[dict[str, Any]] = []
        self.misiuni_ignorate: set[int] = set()
        self.lock = threading.Lock()
        self.opreste = threading.Event()

        self.stats = {
            "cereri_trimise": 0,
            "duplicate_generate": 0,
            "misiuni_pornite": 0,
            "cereri_rezolvate": 0,
            "erori": 0,
        }

    def _incrementeaza(self, cheie: str) -> int:
        with self.lock:
            self.stats[cheie] += 1
            return self.stats[cheie]

    # ------------------------------------------------------------------ verificări inițiale

    def verifica_backend(self) -> None:
        try:
            r_jud = requests.get(f"{self.api}/judete", timeout=5)
            r_jud.raise_for_status()
            judete = {j["cod"].upper() for j in r_jud.json()}
            if self.judet not in judete:
                raise SystemExit(f"Județul '{self.judet}' nu există în backend.")

            r_res = requests.get(f"{self.api}/resurse", timeout=5)
            r_res.raise_for_status()
            for res in r_res.json():
                self.resurse_dupa_nume[res["nume"].lower()] = int(res["id"])
                self.toate_resursele.append(int(res["id"]))
            if not self.toate_resursele:
                raise SystemExit("Backend-ul nu are resurse definite.")

            self._verifica_profil_demo()
        except requests.RequestException as ex:
            raise SystemExit(
                f"Nu pot contacta backend-ul la {self.api}: {ex}\n"
                "Verifică dacă serverul rulează (docker compose up)."
            )

    def _verifica_profil_demo(self) -> None:
        """
        Sondă nedistructivă: o cerere validă ca formă, fără captcha, pentru un județ inexistent.
        Backend-ul verifică întâi captcha, apoi județul, și abia apoi salvează:
          - profil demo (captcha oprit)   → 404 ResursaInexistenta, nu se salvează nimic;
          - alt profil (captcha activ)    → 400 CaptchaInvalid;
          - limita de rată activă/atinsă → 429 PreaMulteCereri.
        Orice alt răspuns e neașteptat: afișăm un avertisment și continuăm (oprirea are loc
        oricum la primul refuz captcha, în trimite_cerere).
        """
        payload = {
            "descriere": "Sonda simulator: verificare profil demo, nu se salveaza.",
            "adresa": "-",
            "latitudine": 45.0,
            "longitudine": 28.0,
            "nrPersoane": 1,
            "areVulnerabili": False,
            "areRaniti": False,
            "nivelUrgenta": "SCAZUT",
            "judetCod": JUDET_SONDA,
            "resurse": [{"resursaId": self.toate_resursele[0], "cantitate": 1}],
            "captchaId": "",
            "captchaRaspuns": None,
            "website": "",
        }
        r = requests.post(f"{self.api}/cereri", json=payload, timeout=10)
        eroare = _cod_eroare(r)
        if r.status_code == 404 and eroare == "ResursaInexistenta":
            return
        if eroare in ("CaptchaInvalid", "PreaMulteCereri") or r.status_code == 429:
            raise SystemExit(_mesaj_profil_gresit(eroare or str(r.status_code), r.status_code))
        print(
            f"[AVERTISMENT] Nu pot confirma profilul demo (sonda a primit {r.status_code} {eroare}). "
            "Continui; simularea se oprește dacă backend-ul cere captcha."
        )

    def _creeaza_incident_scenariu(self) -> None:
        """
        Etapa 2 (IMPLEMENTARE.md): creează un incident activ care acoperă aria scenariului
        și o zonă demo pe hartă, ca cererile generate să se atașeze automat la incident.
        """
        if not self.creeaza_incident:
            return
        try:
            r_login = requests.post(
                f"{self.api}/auth/login",
                json={"email": self.email_coordonator, "parola": self.parola_coordonator},
                timeout=5,
            )
            if r_login.status_code != 200:
                print("[INCIDENT] Nu m-am putut autentifica ca coordonator; continui fără a crea incident.")
                return
            headers = {"Authorization": f"Bearer {r_login.json()['token']}"}
            lat_c, lon_c, raza_km = self._centru_zona()
            marja_km = max(raza_km * 1.35, 6.0)
            d_lat = marja_km / 111.0
            d_lon = marja_km / (111.0 * max(0.2, math.cos(math.radians(lat_c))))
            poligon = {
                "type": "Polygon",
                "coordinates": [[
                    [round(lon_c - d_lon, 5), round(lat_c - d_lat, 5)],
                    [round(lon_c + d_lon, 5), round(lat_c - d_lat, 5)],
                    [round(lon_c + d_lon, 5), round(lat_c + d_lat, 5)],
                    [round(lon_c - d_lon, 5), round(lat_c + d_lat, 5)],
                    [round(lon_c - d_lon, 5), round(lat_c - d_lat, 5)],
                ]],
            }
            tip_incident = TIP_INCIDENT_SCENARIU.get(self.nume_scenariu, "INUNDATIE")
            payload = {
                "tip": tip_incident,
                "nume": f"{self.scenariu['nume']} ({self.judet}) — simulare",
                "descriere": f"Incident creat automat de simulator pentru scenariul '{self.nume_scenariu}'.",
                "judetCod": self.judet,
                "poligonGeojson": json.dumps(poligon),
            }
            r_inc = requests.post(f"{self.api}/incidente", json=payload, headers=headers, timeout=8)
            if r_inc.status_code != 201:
                print(f"[INCIDENT] Nu am putut crea incidentul ({r_inc.status_code}); continui fără el.")
                return
            inc = r_inc.json()
            self.incident_id = int(inc["id"])
            print(f"[INCIDENT #{self.incident_id}] Creat automat: {inc['nume']}")

            # Adăugăm o zonă de risc și un drum blocat pentru vizualizare imediată pe Harta incidentelor.
            tip_zona = "INUNDATA" if tip_incident == "INUNDATIE" else "EXCLUDERE"
            z_lat = d_lat * 0.35
            z_lon = d_lon * 0.35
            poligon_zona = {
                "type": "Polygon",
                "coordinates": [[
                    [round(lon_c - z_lon, 5), round(lat_c - z_lat, 5)],
                    [round(lon_c + z_lon * 0.5, 5), round(lat_c - z_lat, 5)],
                    [round(lon_c + z_lon * 0.5, 5), round(lat_c + z_lat * 0.6, 5)],
                    [round(lon_c - z_lon, 5), round(lat_c + z_lat * 0.6, 5)],
                    [round(lon_c - z_lon, 5), round(lat_c - z_lat, 5)],
                ]],
            }
            requests.post(
                f"{self.api}/incidente/{self.incident_id}/zone",
                json={
                    "tip": tip_zona,
                    "nume": f"Zonă afectată ({self.judet})",
                    "descriere": "Perimetru generat automat la pornirea scenariului.",
                    "geometrieGeojson": json.dumps(poligon_zona),
                },
                headers=headers,
                timeout=5,
            )
            drum_blocat = {
                "type": "LineString",
                "coordinates": [
                    [round(lon_c - z_lon * 0.8, 5), round(lat_c + z_lat * 0.2, 5)],
                    [round(lon_c + z_lon * 0.8, 5), round(lat_c + z_lat * 0.4, 5)],
                ],
            }
            requests.post(
                f"{self.api}/incidente/{self.incident_id}/zone",
                json={
                    "tip": "DRUM_BLOCAT",
                    "nume": "Arteră blocată (simulare)",
                    "descriere": "Acces restricționat în zona scenariului.",
                    "geometrieGeojson": json.dumps(drum_blocat),
                },
                headers=headers,
                timeout=5,
            )
        except requests.RequestException as ex:
            print(f"[INCIDENT] Eroare la crearea incidentului ({ex}); continui simularea.")

    # ------------------------------------------------------------------ generarea cererilor

    def _centru_zona(self) -> tuple[float, float, float]:
        raza = float(self.scenariu.get("zona_implicita", {}).get("raza_km", 10.0))
        centre_scenariu = self.scenariu.get("centre_judete", {}) or {}
        if self.judet in centre_scenariu:
            lat, lon = centre_scenariu[self.judet]
        elif self.judet in CENTRE_JUDETE:
            lat, lon = CENTRE_JUDETE[self.judet]
        else:
            lat, lon = CENTRE_JUDETE[JUDET_REZERVA]
        return float(lat), float(lon), raza

    def _construieste_resurse(self) -> list[dict[str, int]]:
        tipice = self.scenariu.get("resurse_tipice", [])
        alese = self.rng.sample(tipice, k=min(len(tipice), self.rng.randint(1, 3))) if tipice else []
        rezultat = []
        for item in alese:
            res_id = self.resurse_dupa_nume.get(item["nume"].lower())
            if res_id is not None:
                rezultat.append({
                    "resursaId": res_id,
                    "cantitate": self.rng.randint(int(item["min"]), int(item["max"])),
                })
        if not rezultat:
            rezultat.append({"resursaId": self.rng.choice(self.toate_resursele), "cantitate": self.rng.randint(2, 10)})
        return rezultat

    def _alege_descriere(self, nivel: str) -> tuple[str, str | None]:
        """(descriere, reformulare pregătită pentru un eventual duplicat sau None)."""
        perechi = (self.scenariu.get("perechi_duplicate") or {}).get(nivel, [])
        if perechi and self.rng.random() < 0.45:
            p1, p2 = self.rng.choice(perechi)
            return p1, p2
        return self.rng.choice(self.scenariu["sabloane"][nivel]), None

    def _construieste_cerere(self, este_duplicat: bool) -> dict[str, Any]:
        if este_duplicat and self.ultimele_cereri:
            baza = self.rng.choice(self.ultimele_cereri[-5:])
            # Sub 150 m de cererea originală (detectarea folosește 500 m) și același nivel de urgență
            lat, lon = coordonate_in_raza(baza["latitudine"], baza["longitudine"], 0.12, self.rng)
            adresa = baza["adresa"]
            nivel = baza["nivelUrgenta"]
            if baza["reformulare"] is not None:
                descriere = baza["reformulare"]
            elif self.rng.random() < PROBABILITATE_DUPLICAT_IDENTIC:
                descriere = baza["descriere"]
            else:
                descriere = reformuleaza(baza["descriere"], self.rng)
        else:
            lat_c, lon_c, raza = self._centru_zona()
            nivel = alege_ponderat(self.scenariu["distributie_urgenta"], self.rng)
            lat, lon = coordonate_in_raza(lat_c, lon_c, raza, self.rng)
            adresa = self.rng.choice(self.scenariu.get("strazi", ["Str. Principală nr. 1"]))
            descriere, reformulare = self._alege_descriere(nivel)
            self.ultimele_cereri.append({
                "latitudine": lat,
                "longitudine": lon,
                "adresa": adresa,
                "nivelUrgenta": nivel,
                "descriere": descriere,
                "reformulare": reformulare,
            })

        return {
            "descriere": descriere,
            "adresa": adresa,
            "latitudine": lat,
            "longitudine": lon,
            "nrPersoane": self.rng.randint(1, 10),
            "areVulnerabili": self.rng.random() < 0.45,
            "areRaniti": nivel == "CRITIC" and self.rng.random() < 0.65,
            "nivelUrgenta": nivel,
            "judetCod": self.judet,
            "consimtamantGdpr": True,
            "resurse": self._construieste_resurse(),
            "captchaId": "",
            "captchaRaspuns": None,
            "website": "",
        }

    def trimite_cerere(self, sesiune: requests.Session, este_duplicat: bool) -> None:
        payload = self._construieste_cerere(este_duplicat)
        try:
            r = sesiune.post(f"{self.api}/cereri", json=payload, timeout=10)
        except requests.RequestException as ex:
            self._incrementeaza("erori")
            print(f"[EROARE rețea] {ex}")
            return

        if r.status_code in (400, 429):
            eroare = _cod_eroare(r)
            if eroare in ("CaptchaInvalid", "PreaMulteCereri"):
                raise SystemExit(_mesaj_profil_gresit(eroare, r.status_code))

        if r.status_code != 201:
            self._incrementeaza("erori")
            print(f"[EROARE {r.status_code}] {r.text[:160]}")
            return

        date = r.json()
        cod_urm = date["codUrmarire"]
        cod_conf = date["codConfirmare"]
        with self.lock:
            self.coduri_confirmare[cod_urm] = cod_conf
            self.stats["cereri_trimise"] += 1
            numar = self.stats["cereri_trimise"]
            if este_duplicat:
                self.stats["duplicate_generate"] += 1

        eticheta = f"DUPLICAT {payload['nivelUrgenta']}" if este_duplicat else payload["nivelUrgenta"]
        est = f" | est. ML: {date['timpEstimatMinute']} min" if date.get("timpEstimatMinute") else ""
        print(f"[CERERE #{numar}] {cod_urm} ({eticheta}) — {payload['adresa']}{est}")

    # ------------------------------------------------------------------ voluntari

    def _bucla_voluntari(self) -> None:
        """Autentifică voluntarii de test și pornește/finalizează misiunile create de simulator."""
        sesiune = requests.Session()
        tokenuri: list[tuple[str, str]] = []
        for email in EMAILURI_VOLUNTARI:
            try:
                r = sesiune.post(
                    f"{self.api}/auth/login", json={"email": email, "parola": self.parola_voluntari}, timeout=5
                )
                if r.status_code == 200:
                    tokenuri.append((email, r.json()["token"]))
            except requests.RequestException:
                pass

        if not tokenuri:
            print("[VOLUNTARI] Nu s-a putut autentifica niciun cont de voluntar de test "
                  "(verifică RESQ_SIM_PAROLA_VOLUNTARI și profilul backend-ului).")
            return

        print(f"[VOLUNTARI] {len(tokenuri)} voluntari simulați activi.")
        while not self.opreste.is_set():
            for email, token in tokenuri:
                if self.opreste.is_set():
                    break
                try:
                    self._proceseaza_misiuni(sesiune, email, {"Authorization": f"Bearer {token}"})
                except requests.RequestException:
                    pass
            self.opreste.wait(timeout=self.rng_voluntari.uniform(2.5, 5.0))

    def _proceseaza_misiuni(self, sesiune: requests.Session, email: str, headers: dict[str, str]) -> None:
        r = sesiune.get(f"{self.api}/voluntari/misiuni", headers=headers, timeout=5)
        if r.status_code != 200:
            return
        for m in r.json():
            if m.get("blocata"):
                continue
            misiune_id = m["id"]
            cod_urm = m["codUrmarire"]
            with self.lock:
                cod_conf = self.coduri_confirmare.get(cod_urm)
            if cod_conf is None:
                # Misiune care nu provine din această simulare (ex. date demo): nu avem codul
                # cetățeanului, deci n-o pornim și n-o finalizăm.
                if misiune_id not in self.misiuni_ignorate:
                    self.misiuni_ignorate.add(misiune_id)
                    print(f"[VOLUNTAR {email}] Ignor misiunea #{misiune_id} ({cod_urm}): nu e creată de simulator.")
                continue

            status = m.get("status")
            if status == "ACTIVA":
                rp = sesiune.put(f"{self.api}/misiuni/{misiune_id}/pornire", headers=headers, timeout=5)
                if rp.status_code == 200:
                    self._incrementeaza("misiuni_pornite")
                    print(f"[VOLUNTAR {email}] A pornit misiunea #{misiune_id} ({cod_urm})")
            elif status == "IN_LIVRARE":
                rf = sesiune.put(
                    f"{self.api}/misiuni/{misiune_id}/finalizare",
                    headers=headers,
                    json={"codConfirmare": cod_conf},
                    timeout=5,
                )
                if rf.status_code == 200:
                    self._incrementeaza("cereri_rezolvate")
                    print(f"[VOLUNTAR {email}] A finalizat misiunea #{misiune_id} ({cod_urm})")

    # ------------------------------------------------------------------ rulare

    def ruleaza(self) -> None:
        if self.judet not in CENTRE_JUDETE and self.judet not in (self.scenariu.get("centre_judete") or {}):
            print(f"[AVERTISMENT] Nu cunosc centrul județului '{self.judet}'; "
                  f"cererile se generează în jurul centrului {JUDET_REZERVA}.")
        self.verifica_backend()
        print(
            f"=== Pornire simulator ResQ: {self.scenariu['nume']} | Județ: {self.judet} | "
            f"Durată: {self.durata_sec / 60:.1f} min | Rată: ~{self.rata_pe_min}/min ==="
        )
        self._creeaza_incident_scenariu()

        fir_voluntari: threading.Thread | None = None
        if self.simuleaza_voluntari:
            fir_voluntari = threading.Thread(target=self._bucla_voluntari, daemon=True)
            fir_voluntari.start()

        sfarsit = time.monotonic() + self.durata_sec
        interval_mediu = 60.0 / self.rata_pe_min
        sesiune = requests.Session()

        try:
            while time.monotonic() < sfarsit:
                este_duplicat = len(self.ultimele_cereri) > 0 and self.rng.random() < PROBABILITATE_DUPLICAT
                self.trimite_cerere(sesiune, este_duplicat)
                # Variație aleatoare în jurul ratei cerute (±40%)
                pauza = interval_mediu * self.rng.uniform(0.6, 1.4)
                ramas = sfarsit - time.monotonic()
                if ramas <= 0:
                    break
                time.sleep(min(pauza, ramas))
        except KeyboardInterrupt:
            print("\nSimulare întreruptă manual (Ctrl+C).")
        finally:
            self.opreste.set()
            if fir_voluntari is not None:
                fir_voluntari.join(timeout=3.0)
            self._afiseaza_rezumat()

    def _afiseaza_rezumat(self) -> None:
        with self.lock:
            s = dict(self.stats)
        print("\n=== Rezumat simulare ResQ ===")
        print(f"  Cereri trimise:            {s['cereri_trimise']}")
        print(f"  Duplicate intenționate:    {s['duplicate_generate']}")
        print(f"  Misiuni pornite:           {s['misiuni_pornite']}")
        print(f"  Cereri rezolvate:          {s['cereri_rezolvate']}")
        print(f"  Erori:                     {s['erori']}")


def _cod_eroare(r: requests.Response) -> str:
    try:
        corp = r.json()
    except ValueError:
        return ""
    return str(corp.get("eroare", "")) if isinstance(corp, dict) else ""


def _mesaj_profil_gresit(eroare: str, status: int) -> str:
    return (
        f"\n[OPRIT] Backend-ul a respins cererea cu '{eroare}' ({status}).\n"
        "Simulatorul necesită backend-ul pornit în profilul 'demo' "
        "(SPRING_PROFILES_ACTIVE=demo în .env), unde captcha și limita de rată sunt dezactivate."
    )


def parseaza_argumente(argv: list[str]) -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="Simulator de scenarii de urgență pentru ResQ.")
    parser.add_argument("--scenariu", required=True, choices=["inundatie", "cutremur", "incendiu"])
    parser.add_argument("--judet", default="GL", help="Codul auto al județului (ex. GL, B, CJ)")
    parser.add_argument("--durata", type=float, default=10.0, help="Durata simulării în minute")
    parser.add_argument("--rata", type=float, default=6.0, help="Număr mediu de cereri pe minut")
    parser.add_argument("--voluntari", action="store_true", help="Simulează și pornirea/finalizarea misiunilor")
    parser.add_argument("--seed", type=int, default=None, help="Seed fix pentru demonstrații repetabile")
    parser.add_argument("--fara-incident", action="store_true", help="Nu crea automat un incident la pornire")
    parser.add_argument("--url", default="http://localhost:8080", help="URL-ul de bază al backendului")
    return parser.parse_args(argv)


def main() -> None:
    for flux in (sys.stdout, sys.stderr):
        reconfigure = getattr(flux, "reconfigure", None)
        if reconfigure is not None:
            try:
                reconfigure(encoding="utf-8", errors="replace")
            except (OSError, ValueError):
                pass
    args = parseaza_argumente(sys.argv[1:])
    scenariu = incarca_scenariu(args.scenariu)
    sim = SimulatorResq(
        base_url=args.url,
        scenariu=scenariu,
        judet=args.judet,
        durata_min=args.durata,
        rata_pe_min=args.rata,
        simuleaza_voluntari=args.voluntari,
        seed=args.seed,
        nume_scenariu=args.scenariu,
        creeaza_incident=not args.fara_incident,
    )
    sim.ruleaza()


if __name__ == "__main__":
    main()
