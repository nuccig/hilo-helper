"""O que mudou na versão instalada. Abre sozinha depois de uma atualização e pelo Menu."""
from __future__ import annotations

import tkinter as tk
import webbrowser

from . import VERSAO, textos
from .painel import TINTA
from .pastas import PROJETO
from .textos import t as txt
from .tutorial import FUNDO, Botao

LARG = 460


class Novidades:
    def __init__(self, painel):
        self.painel = painel
        px, r = painel.px, painel.raiz
        self.janela = j = tk.Toplevel(r, bg=FUNDO)
        j.resizable(False, False)
        j.attributes("-topmost", True)
        self.corpo = tk.Frame(j, bg=FUNDO)
        self.corpo.pack(fill="both", padx=px(24), pady=(px(16), px(8)))
        self.b_fechar = Botao(painel, j, self.fechar, principal=True)
        self.b_fechar.pack(side="right", padx=(px(8), px(24)), pady=(px(4), px(18)))
        self.b_todas = Botao(painel, j, lambda: webbrowser.open(f'{PROJETO["SITE_URL"]}?lang={textos.idioma}#novidades'))
        self.b_todas.pack(side="right", pady=(px(4), px(18)))
        j.protocol("WM_DELETE_WINDOW", self.fechar)
        j.bind("<Escape>", lambda _: self.fechar())
        x = max(0, min(r.winfo_x() + px(424), j.winfo_screenwidth() - px(LARG + 16)))
        j.geometry(f"+{x}+{r.winfo_y()}")
        self.mostrar()
        self.b_fechar.focus_set()

    def mostrar(self):
        """Monta do zero: ao abrir e ao trocar o idioma."""
        px, corpo, fonte = self.painel.px, self.corpo, self.painel.fonte
        for w in corpo.winfo_children():
            w.destroy()
        titulo = txt("novidades.titulo", versao=VERSAO)
        self.janela.title(titulo)
        self.b_fechar.rotular(txt("estat.fechar"))
        self.b_todas.rotular(txt("novidades.todas"))
        tk.Label(corpo, text=titulo, bg=FUNDO, fg=TINTA, font=fonte(24, "Segoe UI Black"), anchor="w", justify="left",
                 wraplength=px(LARG - 48)).pack(fill="x", pady=(0, px(6)))
        for frase in textos.novidades():
            linha = tk.Frame(corpo, bg=FUNDO)
            linha.pack(fill="x", pady=(px(8), 0))
            tk.Label(linha, text="\u2022", bg=FUNDO, fg=TINTA, font=fonte(14)).pack(side="left", anchor="n")
            tk.Label(linha, text=frase, bg=FUNDO, fg=TINTA, font=fonte(14), anchor="w", justify="left",
                     wraplength=px(LARG - 48 - 22)).pack(side="left", padx=(px(8), 0))
        tk.Frame(corpo, bg=FUNDO, width=px(LARG - 48), height=px(8)).pack()

    def fechar(self):
        self.painel.novidades = None
        self.janela.destroy()
