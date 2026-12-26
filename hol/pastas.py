"""Onde ficam os arquivos do programa, os do usuário e as preferências dele."""
from __future__ import annotations

import json
import os
import sys
from pathlib import Path

EH_MAC = sys.platform == "darwin"                          # ler como pastas.EH_MAC: os testes forçam o outro sistema
INSTALADO = bool(getattr(sys, "frozen", False))             # empacotado pelo PyInstaller
RECURSOS = Path(sys._MEIPASS) if INSTALADO else Path(__file__).resolve().parent.parent


def pasta_usuario(plataforma: str, ambiente, casa: Path) -> Path:
    """Onde o app empacotado guarda o que é do usuário."""
    if plataforma == "darwin":
        return casa / "Library" / "Application Support" / "HiLo Helper"
    return Path(ambiente.get("LOCALAPPDATA") or casa) / "HiLo Helper"


# Instalado, a pasta do programa é trocada a cada versão: o que é do usuário mora fora dela.
USUARIO = pasta_usuario(sys.platform, os.environ, Path.home()) if INSTALADO else RECURSOS
DADOS = USUARIO / "dados"
REGISTROS = USUARIO / "registros"
PREFERENCIAS = USUARIO / "preferencias.json"

PROJETO = json.loads((RECURSOS / "projeto.json").read_text(encoding="utf-8"))


def ler_preferencias() -> dict:
    try:
        lido = json.loads(PREFERENCIAS.read_text(encoding="utf-8"))
        return lido if isinstance(lido, dict) else {}
    except (OSError, ValueError):
        return {}


def gravar_preferencias(**novas):
    USUARIO.mkdir(parents=True, exist_ok=True)
    temp = PREFERENCIAS.with_suffix(".tmp")
    temp.write_text(json.dumps({**ler_preferencias(), **novas}, ensure_ascii=False, indent=2), encoding="utf-8")
    temp.replace(PREFERENCIAS)
