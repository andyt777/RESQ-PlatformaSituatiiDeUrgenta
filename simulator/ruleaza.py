#!/usr/bin/env python3
"""
Simulator de scenarii ResQ pentru demonstrații live (SPEC 11).

Trimite cereri reale prin API-ul backendului (profilul `demo`, fără captcha și fără limită
de rată), generează ~10% duplicate intenționate și, cu `--voluntari`, simulează pornirea și
finalizarea misiunilor alocate cu codul corect de confirmare.

Exemplu:
    python simulator/ruleaza.py --scenariu inundatie --judet GL --durata 10 --rata 6 --voluntari --seed 42
"""

from __future__ import annotations

import argparse
import math
from pathlib import Path
import random
import sys
import threading
import time
from typing import Any

import requests
import yaml

SCENARII_DIR = Path(__file__).resolve().parent / "scenarii"

CONTURI_VOLUNTARI = [
    ("voluntar@resq.ro", "Volunt123!"),
    ("voluntar2@resq.ro", "Volunt123!"),
    ("voluntar3@resq.ro", "Volunt123!"),
    ("voluntar4@resq.ro", "Volunt123!"),
    ("voluntar5@resq.ro", "Volunt123!"),
    ("voluntar6@resq.ro", "Volunt123!"),
    ("voluntar7@resq.ro", "Volunt123!"),
]
COD_TEST_IMPLICIT = "123456"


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
    ):
        self.api = base_url.rstrip("/") + "/api"
        self.scenariu = scenariu
        self.judet = judet.strip().upper()
        self.durata_sec = max(1.0, durata_min * 60.0)
        self.rata_pe_min = max(0.5, rata_pe_min)
        self.simuleaza_voluntari = simuleaza_voluntari
        self.rng = random.Random(seed)

        self.resurse_dupa_nume: dict[str, int] = {}
        self.toate_resursele: list[int] = []
        self.coduri_confirmare: dict[str, str] = {}  # codUrmarire -> codConfirmare (6 cifre)
        self.ultimele_cereri: list[dict[str, Any]] = []
        self.lock = threading.Lock()
        self.opreste = threading.Event()

        self.stats = {
            "cereri_trimise": 0,
            "duplicate_generate": 0,
            "misiuni_pornite": 0,
            "cereri_rezolvate": 0,
            "erori": 0,
        }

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
        except requests.RequestException as ex:
            raise SystemExit(
                f"Nu pot contacta backend-ul la {self.api}: {ex}\n"
                "Verifică dacă serverul rulează (docker compose up)."
            )

    def _centru_zona(self) -> tuple[float, float, float]:
        centre = self.scenariu.get("centre_judete", {})
        if self.judet in centre:
            lat, lon = centre[self.judet]
        else:
            zona = self.scenariu["zona_implicita"]
            lat, lon = zona["latitudine"], zona["longitudine"]
        raza = float(self.scenariu["zona_implicita"].get("raza_km", 10.0))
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

    def _construieste_cerere(self, este_duplicat: bool) -> dict[str, Any]:
        lat_c, lon_c, raza = self._centru_zona()
        nivel = alege_ponderat(self.scenariu["distributie_urgenta"], self.rng)

        if este_duplicat and self.ultimele_cereri:
            baza = self.rng.choice(self.ultimele_cereri[-5:])
            # Sub 150 m de cererea originală (DBSCAN folosește 500 m)
            lat, lon = coordonate_in_raza(baza["latitudine"], baza["longitudine"], 0.12, self.rng)
            adresa = baza["adresa"]
            descriere = baza["descriere_duplicat"]
            nivel = baza["nivelUrgenta"]
        else:
            lat, lon = coordonate_in_raza(lat_c, lon_c, raza, self.rng)
            adresa = self.rng.choice(self.scenariu.get("strazi", ["Str. Principală nr. 1"]))
            perechi = self.scenariu.get("perechi_duplicate", [])
            if perechi and self.rng.random() < 0.45:
                p1, p2 = self.rng.choice(perechi)
                descriere = p1
                descriere_dup = p2
            else:
                descriere = self.rng.choice(self.scenariu["sabloane"][nivel])
                descriere_dup = descriere

            self.ultimele_cereri.append({
                "latitudine": lat,
                "longitudine": lon,
                "adresa": adresa,
                "nivelUrgenta": nivel,
                "descriere_duplicat": descriere_dup,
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
            "resurse": self._construieste_resurse(),
            "captchaId": "",
            "captchaRaspuns": None,
            "website": "",
        }

    def trimite_cerere(self, este_duplicat: bool) -> None:
        payload = self._construieste_cerere(este_duplicat)
        try:
            r = requests.post(f"{self.api}/cereri", json=payload, timeout=10)
        except requests.RequestException as ex:
            self.stats["erori"] += 1
            print(f"[EROARE rețea] {ex}")
            return

        if r.status_code in (400, 429):
            try:
                corp = r.json()
            except ValueError:
                corp = {}
            eroare = corp.get("eroare", "")
            if eroare in ("CaptchaInvalid", "PreaMulteCereri"):
                raise SystemExit(
                    f"\n[OPRIT] Backend-ul a respins cererea cu '{eroare}' ({r.status_code}).\n"
                    "Simulatorul necesită backend-ul pornit în profilul 'demo' "
                    "(SPRING_PROFILES_ACTIVE=demo în .env), unde captcha și limita de rată sunt dezactivate."
                )

        if r.status_code != 201:
            self.stats["erori"] += 1
            print(f"[EROARE {r.status_code}] {r.text[:160]}")
            return

        date = r.json()
        cod_urm = date["codUrmarire"]
        cod_conf = date["codConfirmare"]
        with self.lock:
            self.coduri_confirmare[cod_urm] = cod_conf
            self.stats["cereri_trimise"] += 1
            if este_duplicat:
                self.stats["duplicate_generate"] += 1

        eticheta = "DUPLICAT" if este_duplicat else payload["nivelUrgenta"]
        est = f" | est. ML: {date['timpEstimatMinute']} min" if date.get("timpEstimatMinute") else ""
        print(f"[CERERE #{self.stats['cereri_trimise']}] {cod_urm} ({eticheta}) — {payload['adresa']}{est}")

    def _bucla_voluntari(self) -> None:
        """Autentifică voluntarii de test și pornește/finalizează misiunile alocate."""
        tokenuri: list[tuple[str, str]] = []
        for email, parola in CONTURI_VOLUNTARI:
            try:
                r = requests.post(f"{self.api}/auth/login", json={"email": email, "parola": parola}, timeout=5)
                if r.status_code == 200:
                    tokenuri.append((email, r.json()["token"]))
            except requests.RequestException:
                pass

        if not tokenuri:
            print("[VOLUNTARI] Nu s-a putut autentifica niciun cont de voluntar de test.")
            return

        print(f"[VOLUNTARI] {len(tokenuri)} voluntari simulați activi.")
        while not self.opreste.is_set():
            for email, token in tokenuri:
                if self.opreste.is_set():
                    break
                headers = {"Authorization": f"Bearer {token}"}
                try:
                    r = requests.get(f"{self.api}/voluntari/misiuni", headers=headers, timeout=5)
                    if r.status_code != 200:
                        continue
                    for m in r.json():
                        if m.get("blocata"):
                            continue
                        status = m.get("status")
                        misiune_id = m["id"]
                        cod_urm = m["codUrmarire"]
                        if status == "ACTIVA":
                            rp = requests.put(f"{self.api}/misiuni/{misiune_id}/pornire", headers=headers, timeout=5)
                            if rp.status_code == 200:
                                with self.lock:
                                    self.stats["misiuni_pornite"] += 1
                                print(f"[VOLUNTAR {email}] A pornit misiunea #{misiune_id} ({cod_urm})")
                        elif status == "IN_LIVRARE":
                            with self.lock:
                                cod_conf = self.coduri_confirmare.get(cod_urm, COD_TEST_IMPLICIT)
                            rf = requests.put(
                                f"{self.api}/misiuni/{misiune_id}/finalizare",
                                headers=headers,
                                json={"codConfirmare": cod_conf},
                                timeout=5,
                            )
                            if rf.status_code == 200:
                                with self.lock:
                                    self.stats["cereri_rezolvate"] += 1
                                print(f"[VOLUNTAR {email}] A finalizat misiunea #{misiune_id} ({cod_urm})")
                except requests.RequestException:
                    pass
            self.opreste.wait(timeout=self.rng.uniform(2.5, 5.0))

    def ruleaza(self) -> None:
        self.verifica_backend()
        print(
            f"=== Pornire simulator ResQ: {self.scenariu['nume']} | Județ: {self.judet} | "
            f"Durată: {self.durata_sec / 60:.1f} min | Rată: ~{self.rata_pe_min}/min ==="
        )

        fir_voluntari: threading.Thread | None = None
        if self.simuleaza_voluntari:
            fir_voluntari = threading.Thread(target=self._bucla_voluntari, daemon=True)
            fir_voluntari.start()

        sfarsit = time.monotonic() + self.durata_sec
        interval_mediu = 60.0 / self.rata_pe_min

        try:
            while time.monotonic() < sfarsit:
                este_duplicat = len(self.ultimele_cereri) > 0 and self.rng.random() < 0.12
                self.trimite_cerere(este_duplicat)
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

        print("\n=== Rezumat simulare ResQ ===")
        print(f"  Cereri trimise:            {self.stats['cereri_trimise']}")
        print(f"  Duplicate intenționate:    {self.stats['duplicate_generate']}")
        print(f"  Misiuni pornite:           {self.stats['misiuni_pornite']}")
        print(f"  Cereri rezolvate:          {self.stats['cereri_rezolvate']}")
        print(f"  Erori:                     {self.stats['erori']}")


def parseaza_argumente(argv: list[str]) -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="Simulator de scenarii de urgență pentru ResQ.")
    parser.add_argument("--scenariu", required=True, choices=["inundatie", "cutremur", "incendiu"])
    parser.add_argument("--judet", default="GL", help="Codul auto al județului (ex. GL, B, CJ)")
    parser.add_argument("--durata", type=float, default=10.0, help="Durata simulării în minute")
    parser.add_argument("--rata", type=float, default=6.0, help="Număr mediu de cereri pe minut")
    parser.add_argument("--voluntari", action="store_true", help="Simulează și pornirea/finalizarea misiunilor")
    parser.add_argument("--seed", type=int, default=None, help="Seed fix pentru demonstrații repetabile")
    parser.add_argument("--url", default="http://localhost:8080", help="URL-ul de bază al backendului")
    return parser.parse_args(argv)


def main() -> None:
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
    )
    sim.ruleaza()


if __name__ == "__main__":
    main()
