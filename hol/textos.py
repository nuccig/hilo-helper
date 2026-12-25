"""Textos da interface: um arquivo por idioma em hol/idiomas/. Registros e comandos de terminal ficam fora."""
from __future__ import annotations

import json
import locale
import sys
from pathlib import Path

from . import VERSAO, pastas
from .pastas import RECURSOS, ler_preferencias

IDIOMAS = {"en": "English", "pt": "Português", "es": "Español", "de": "Deutsch", "ru": "Русский"}
_TODOS = {i: json.loads((Path(__file__).parent / "idiomas" / f"{i}.json").read_text(encoding="utf-8")) for i in IDIOMAS}


def detectar() -> str:
    """Idioma do sistema, ou inglês quando não temos tradução."""
    if pastas.EH_MAC:                               # app aberto pelo Finder não tem LANG
        try:
            from Foundation import NSLocale
            codigo = str(NSLocale.preferredLanguages()[0])
        except Exception:
            codigo = locale.getlocale()[0] or ""
    elif sys.platform.startswith("win"):
        import ctypes
        codigo = locale.windows_locale.get(ctypes.windll.kernel32.GetUserDefaultUILanguage(), "")
    else:
        codigo = locale.getlocale()[0] or ""
    return codigo[:2].lower() if codigo[:2].lower() in IDIOMAS else "en"


def _inicial() -> str:
    salvo = ler_preferencias().get("idioma")
    return salvo if salvo in IDIOMAS else detectar()


idioma = _inicial()


def usar(novo: str):
    global idioma
    idioma = novo


def t(chave: str, **valores) -> str:
    """No Mac, "<chave>.mac" ganha de "<chave>" quando existe."""
    if pastas.EH_MAC and f"{chave}.mac" in _TODOS["en"]:
        chave += ".mac"
    texto = _TODOS[idioma].get(chave) or _TODOS["en"].get(chave, chave)
    return texto.format(**valores) if valores else texto


def novidades() -> list:
    """O que mudou nesta versão, no idioma atual. São as frases do site (site/idiomas), para não escrever duas vezes."""
    prefixo = f"novidades.{VERSAO.replace('.', '')}."
    try:
        tabela = json.loads((RECURSOS / "site" / "idiomas" / f"{idioma}.json").read_text(encoding="utf-8"))
    except (OSError, ValueError):
        return []
    return [frase for chave, frase in tabela.items() if chave.startswith(prefixo)]


def tn(chave: str, n: int, **valores) -> str:
    """Escolhe entre "<chave>.um" e "<chave>.varios"."""
    return t(f"{chave}.{'um' if n == 1 else 'varios'}", n=n, **valores)
