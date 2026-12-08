"""Normalizare text românesc (eliminare diacritice și litere mici) pentru TF-IDF."""

from __future__ import annotations

import re
import unicodedata


_SPATII = re.compile(r"\s+")
_NON_ALNUM = re.compile(r"[^a-z0-9\s]")


def normalizeaza_text(text: str) -> str:
    """Elimină diacriticele românești, trece în litere mici și curăță punctuația."""
    if not text:
        return ""
    # Normalizare NFD pentru eliminarea semnelor diacritice (ă, â, î, ș, ț, ş, ţ)
    fara_diacritice = "".join(
        ch for ch in unicodedata.normalize("NFD", text.lower()) if unicodedata.category(ch) != "Mn"
    )
    curatat = _NON_ALNUM.sub(" ", fara_diacritice)
    return _SPATII.sub(" ", curatat).strip()
