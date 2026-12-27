"""Autoteste, sem celular nem janela:  python -m hol.testes

Sem a base de cartas (dados/), só roda a parte que não depende dela; --completo exige a base.
"""
from __future__ import annotations

import hashlib
import io
import json
import os
import plistlib
import re
import subprocess
import sys
import tempfile
import time
import zipfile
from pathlib import Path
from types import SimpleNamespace
from urllib.parse import parse_qs, urlsplit

import cv2
import numpy as np

from . import VERSAO, captura, pastas, rede, textos
from .app import Ajudante, Conselho, Fim, Firme, Runs, carregar_config
from .pastas import DADOS, PROJETO, RECURSOS
from .visao import LADO, LADO_MINI, MESMO_DESENHO, Caixa, Dica, Leitor, Leitura


def chaves_sem_texto(pasta: Path) -> set:
    """Chaves citadas no Kotlin que não existem em en.json. Sem a pasta (app instalado), nada a conferir."""
    en = textos._TODOS["en"]
    espacos = "|".join(sorted({k.split(".")[0] for k in en if "." in k}))
    # "android.permission.X" e afins são nomes do SDK, não frases
    citada = rf'"(?!android\.(?:permission|intent|settings|provider)\.)((?:{espacos})\.(?:\$\{{[^}}"]*\}}|\$\w+|[\w.])*)"'
    faltam = set()
    for arquivo in pasta.rglob("*.kt"):
        codigo = arquivo.read_text(encoding="utf-8")
        # a chave sem ponto ("cafe") só se reconhece na chamada t("...")
        for chave in re.findall(citada, codigo) + re.findall(r'\btn?\(\s*"(\w+)"', codigo):
            partes = re.split(r"\$\{[^}]*\}|\$\w+", chave)
            molde = r"\w+".join(map(re.escape, partes)) + (r".+" if chave.endswith(".") else r"(\.um|\.varios)?")
            if not any(re.fullmatch(molde, k) for k in en):
                faltam.add(chave)
    return faltam


def testar_textos():
    en = textos._TODOS["en"]
    campos = lambda s: set(re.findall(r"\{(\w+)\}", s))
    for idioma, tabela in textos._TODOS.items():
        assert tabela.keys() == en.keys(), (idioma, tabela.keys() ^ en.keys())
        for chave, texto in tabela.items():
            assert campos(texto) == campos(en[chave]), (idioma, chave)
    # todo código de estado que o app emite tem título e ajuda; toda chave citada existe
    fonte = "\n".join((Path(__file__).parent / f"{m}.py").read_text(encoding="utf-8")
                      for m in ("app", "captura", "visao", "painel", "tutorial", "demo", "rede", "estatisticas", "novidades"))
    codigos = set(re.findall(r'(?:status=|\.motivo = |(?<!metodo, self)\.erro(?:, self\.detalhe)? = |cap\.detalhe = None, )"(\w+)"', fonte))
    assert len(codigos) >= 12, codigos
    for c in codigos - {"sem_dicas"}:                    # sem_dicas não vira tela: é o aviso.sem_dicas
        assert f"estado.{c}.titulo" in en and f"estado.{c}.ajuda" in en, c
    prefixos = {k.rsplit(".", 1)[0] for k in en}
    for chave in re.findall(r'"((?:aviso|recado|menu|tutorial|demo|dica|frase|bug|estat|novidades|rodape)\.[\w.]+)"', fonte):
        assert chave in en or chave in prefixos, chave
    # o mesmo para o Kotlin do Android, e "<chave>.android" tem a chave base
    faltam = chaves_sem_texto(Path(__file__).parent.parent / "android" / "app" / "src" / "main" / "kotlin")
    assert not faltam, faltam
    with tempfile.TemporaryDirectory() as pasta:                # prova que a busca acha o que falta
        (Path(pasta) / "Controle.kt").write_text(
            't("android.nao_existe"); t("estado.$status.titulo"); t("demo.${v.name}.texto"); t("estado." + x)\n'
            'tn("frase.possiveis", n); t("android.permission.CAMERA"); t("cafe"); t("nao_existe")', encoding="utf-8")
        assert chaves_sem_texto(Path(pasta)) == {"android.nao_existe", "nao_existe"}, chaves_sem_texto(Path(pasta))
    for chave in en:
        # nestas duas, "android" é o celular espelhado no PC, não a variante do app
        if chave not in ("tutorial.celular.android", "tutorial.estado.sem_janela.android"):
            assert not chave.endswith(".android") or chave[:-8] in en, chave


def testar_mac():
    """A camada do macOS, ligada e desligada à força: roda em qualquer sistema."""
    en = textos._TODOS["en"]
    for chave in en:
        assert not chave.endswith(".mac") or chave[:-4] in en, chave
    # as chaves que o guia monta na hora escapam da regex de testar_textos
    guia = [f"tutorial.{q}.{f}" for q in ("celular", "iphone", "android", "jogar") for f in ("titulo", "texto")]
    guia += [f"tutorial.{q}.{n}{d}" for q in ("iphone", "android") for n in (1, 2, 3) for d in ("", ".dica")]
    guia += [f"tutorial.{q}.link" for q in ("iphone", "android")]
    guia += [f"tutorial.celular.{q}{c}" for q in ("iphone", "android") for c in ("", ".como")]
    guia += [f"tutorial.passo.{n}" for n in ("celular", "espelhar", "jogar")]
    guia += [f"tutorial.estado.sem_janela.{q}" for q in ("iphone", "android")]
    guia += [f"tutorial.estado.{e}" for e in ("sem_celular", "minimizada", "janela_pequena", "apertado", "achou", "sem_permissao")]
    guia += [f"tutorial.jogar.{v}" for v in ("ACIMA", "ABAIXO", "PULAR")]
    guia += ["tutorial.abrir_ajustes", "tutorial.outra_janela", "selo.experimental"]
    proibido = re.compile(r"AirMirror|Windows|\.exe|\b(PC|ПК)\b")
    antes = textos.idioma, pastas.EH_MAC
    try:
        for mac in (False, True):
            pastas.EH_MAC = mac
            for idioma, tabela in textos._TODOS.items():
                textos.usar(idioma)
                for chave in guia:
                    assert textos.t(chave) != chave, (mac, idioma, chave)
                for chave in tabela:
                    if chave.endswith(".mac"):
                        continue
                    if not mac:
                        assert textos.t(chave) == tabela[chave], (idioma, chave)
                    elif chave.startswith(("tutorial.", "estado.", "menu.", "recado.")) and not chave.startswith("estado.so_windows."):
                        assert not proibido.search(textos.t(chave)), (idioma, chave, textos.t(chave))
        textos.usar("en")
        assert textos.t("menu.bug") == "Tell me what broke"

        # pasta do usuário nas duas plataformas
        casa = Path("casa")
        assert pastas.pasta_usuario("darwin", {}, casa) == casa / "Library" / "Application Support" / "HiLo Helper"
        assert pastas.pasta_usuario("win32", {"LOCALAPPDATA": "local"}, casa) == Path("local") / "HiLo Helper"
        assert pastas.pasta_usuario("win32", {}, casa) == casa / "HiLo Helper"

        if sys.platform == "darwin":                     # no Mac de verdade: as chamadas que o app protege aparecem no log
            from AppKit import NSWorkspace
            from Foundation import NSLocale
            print("macOS: idiomas", list(NSLocale.preferredLanguages()), "| reduzir movimento",
                  NSWorkspace.sharedWorkspace().accessibilityDisplayShouldReduceMotion(), "|", rede.sistema())

        guardado = rede.platform, rede.INSTALADO
        rede.platform = SimpleNamespace(mac_ver=lambda: ("15.7", ("", "", ""), ""), machine=lambda: "arm64")
        rede.INSTALADO = True
        try:
            assert rede.sistema() == "macOS 15.7 (arm64)"
            assert parse_qs(urlsplit(rede.url_issue()).query)["os"] == ["macOS 15.7 (arm64)"]     # o formulário chega com o Mac
            assert not rede.atualiza_sozinho({"url": "u", "sha256": "s"})
        finally:
            rede.platform, rede.INSTALADO = guardado

        # o Mac diz o idioma pelo Foundation; sem ele, o app abre assim mesmo
        guardado = sys.modules.get("Foundation")
        try:
            for preferidos, esperado in ((["pt-BR", "en-US"], "pt"), (["ru-RU"], "ru"), (["fr-FR"], "en")):
                sys.modules["Foundation"] = SimpleNamespace(NSLocale=SimpleNamespace(preferredLanguages=lambda p=preferidos: p))
                assert textos.detectar() == esperado, preferidos
            sys.modules["Foundation"] = None                 # None faz o import falhar
            assert textos.detectar() in textos.IDIOMAS
        finally:
            if guardado is None:
                sys.modules.pop("Foundation", None)
            else:
                sys.modules["Foundation"] = guardado
    finally:
        textos.usar(antes[0])
        pastas.EH_MAC = antes[1]


def testar_site():
    pasta = RECURSOS / "site"
    tabelas = {i: json.loads((pasta / "idiomas" / f"{i}.json").read_text(encoding="utf-8")) for i in textos.IDIOMAS}
    for idioma, tabela in tabelas.items():
        assert tabela.keys() == tabelas["en"].keys(), (idioma, tabela.keys() ^ tabelas["en"].keys())
    citadas = set(re.findall(r'data-t="([\w.]+)"', (pasta / "index.html").read_text(encoding="utf-8")))
    assert citadas <= tabelas["en"].keys(), citadas - tabelas["en"].keys()
    for arquivo in ("site/app.js", "README.md", ".github/workflows/build.yml"):     # o mesmo nome do zip nos três
        assert "HiLo-Helper-macOS.zip" in (RECURSOS / arquivo).read_text(encoding="utf-8"), f"{arquivo} sem o zip do Mac"
    for idioma, tabela in tabelas.items():               # o bloco de Mac cita os nomes que o app mostra
        app = textos._TODOS[idioma]
        assert app["menu.bug.mac"] in tabela["mac.texto"], (idioma, "mac.texto")
        assert app["tutorial.abrir_ajustes"] in tabela["mac.3.texto"], (idioma, "mac.3.texto")
        assert app["menu.bug.android"] in tabela["apk.texto"], (idioma, "apk.texto")     # e o de Android, idem
        assert app["android.comecar"] in tabela["apk.4.texto"], (idioma, "apk.4.texto")
    for arquivo in ("site/app.js", "README.md", ".github/workflows/build.yml"):     # e o do APK
        assert "HiLo-Helper.apk" in (RECURSOS / arquivo).read_text(encoding="utf-8"), f"{arquivo} sem o APK"
    assert f'({PROJETO["BMC_URL"]})' in (RECURSOS / "README.md").read_text(encoding="utf-8"), "README com outro link de café"
    usuario = PROJETO["BMC_URL"].rstrip("/").rsplit("/", 1)[-1]
    assert f"buy_me_a_coffee: {usuario}\n" in (RECURSOS / ".github" / "FUNDING.yml").read_text(encoding="utf-8"), "FUNDING.yml com outro usuário"


def testar_novidades():
    assert f"## {VERSAO} (" in (RECURSOS / "CHANGELOG.md").read_text(encoding="utf-8"), "CHANGELOG.md sem a versão atual"
    assert f"<h3>{VERSAO} " in (RECURSOS / "site" / "index.html").read_text(encoding="utf-8"), "site sem as novidades da versão atual"
    antes = textos.idioma
    for idioma in textos.IDIOMAS:                        # a janela de novidades do app mostra essas mesmas frases
        textos.usar(idioma)
        assert textos.novidades(), f"sem novidades da {VERSAO} em {idioma}"
    textos.usar(antes)
    # instalação nova vê o guia; quem atualizou (1.1.2 não gravava a versão) vê as novidades uma vez
    from .painel import abre_ao_iniciar
    assert [abre_ao_iniciar(p) for p in ({}, {"idioma": "pt"}, {"tutorial_visto": True}, {"tutorial_visto": True, "versao_vista": "1.1.2"},
                                         {"tutorial_visto": True, "versao_vista": VERSAO})] == ["tutorial", "tutorial", "novidades", "novidades", ""]


def testar_rede():
    assert rede.numeros("v1.10.0") > rede.numeros("1.9.3")
    antes = textos.idioma
    for idioma in textos.IDIOMAS:                        # os ids do link têm que existir no modelo da issue
        textos.usar(idioma)
        q = parse_qs(urlsplit(rede.url_issue()).query)
        modelo = (RECURSOS / ".github" / "ISSUE_TEMPLATE" / q["template"][0]).read_text(encoding="utf-8")
        for campo in q.keys() - {"template", "title"}:
            assert f"id: {campo}\n" in modelo, (idioma, campo)
        exemplo = re.search(r'id: os\n.*?placeholder: "([^"]*)"', modelo, re.S)[1]        # para quem abre à mão
        assert all(nome in exemplo for nome in ("Windows", "macOS", "Android")), (idioma, exemplo)

    # dicas não reconhecidas no link: as 3 últimas, sem repetir; sem nenhuma, só o modelo
    detalhes = lambda: parse_qs(urlsplit(rede.url_issue()).query, keep_blank_values=True)["details"][0]
    guardadas, rede.desconhecidas = rede.desconhecidas, ()
    for idioma in textos.IDIOMAS:
        textos.usar(idioma)
        rede.desconhecidas = ()
        assert detalhes() == textos.t("bug.modelo")
        for campo, valor, nome, nota in (("nacao", 7, "Belgium", 0.4), ("clube", 7, "Everton", 0.41), ("clube", 327, "Beşiktaş", 0.3),
                                         ("clube", 7, "Everton", 0.4987), ("tipo", "rare_gold", "Gold", 0.2)):
            rede.anotar_desconhecida(campo, valor, nome, nota, 0.5)
        linhas = [li for li in detalhes().splitlines() if li.startswith("- ")]
        clube, tipo = textos.t("campo.clube"), textos.t("campo.tipo")
        assert linhas == [f"- {clube}: Beşiktaş (327), 0.300 / 0.500", f"- {clube}: Everton (7), 0.499 / 0.500",
                          f"- {tipo}: Gold (rare_gold), 0.200 / 0.500"], linhas
        assert detalhes().startswith(textos.t("bug.modelo").rstrip("\n")) and len(rede.url_issue()) < 1500, len(rede.url_issue())
    rede.desconhecidas = guardadas
    textos.usar(antes)

    def pacote(versao, cartas="[[1]]"):
        b = io.BytesIO()
        with zipfile.ZipFile(b, "w") as z:
            z.writestr("cartas.json", '{"cartas": %s}' % cartas)
        return b.getvalue(), {"versao": versao, "sha256": hashlib.sha256(b.getvalue()).hexdigest()}

    guardada = rede.DADOS
    with tempfile.TemporaryDirectory() as tmp:
        rede.DADOS = Path(tmp) / "dados"
        try:
            rede.instalar_cartas(*pacote("1"))
            rede.instalar_cartas(*pacote("2"))
            assert rede._ler_info(rede.DADOS)["versao"] == "2" and not rede.cartas_locais()
            corrompido, vazio = (pacote("3")[0] + b"x", pacote("3")[1]), pacote("3", "[]")
            for ruim in (corrompido, vazio):             # download ruim nunca toma o lugar da base boa
                try:
                    rede.instalar_cartas(*ruim)
                except (ValueError, IndexError):
                    pass
                else:
                    raise AssertionError("aceitou um pacote ruim")
                assert rede._ler_info(rede.DADOS)["versao"] == "2"
        finally:
            rede.DADOS = guardada

    # no Mac, release sem o arquivo de Mac não é novidade (issue 32)
    tag = f"v{rede.numeros(VERSAO)[0] + 1}.0.0"
    exe = {"name": "HiLo-Helper-Setup.exe", "digest": "sha256:aaa", "browser_download_url": "https://x/setup.exe"}
    zip_mac = {"name": "HiLo-Helper-macOS.zip", "digest": "sha256:bbb", "browser_download_url": "https://x/mac.zip"}
    esperado = {"versao": tag[1:], "url": "https://x/setup.exe", "sha256": "aaa"}
    guardados = rede._abrir, pastas.EH_MAC
    try:
        for mac, assets, resposta in ((False, [exe], esperado), (False, [exe, zip_mac], esperado),
                                      (True, [exe, zip_mac], esperado), (True, [exe], None)):
            pastas.EH_MAC = mac
            rede._abrir = lambda url, timeout: json.dumps({"tag_name": tag, "assets": assets}).encode()
            novo = rede.programa_novo()
            assert novo == resposta, f"mac={mac}, {[a['name'] for a in assets]}: {novo}"
    finally:
        rede._abrir, pastas.EH_MAC = guardados


def testar_firme():
    """Sequências reais de leitura em que a resposta mudava no meio da rodada."""
    def ler(firme, agora, *dicas, stat="def", atual=45):
        c = Conselho(pronto=True, previsao=SimpleNamespace(stat=stat, atual=atual), leitura=Leitura(dicas=[
            d if isinstance(d, Dica) else Dica(d[0], d[1] if d[1:] else None, 0.9, (0, 0, 1), None, list(d[2:])) for d in dicas]))
        return c, firme.ler(c, agora)

    ouro, psg, cb, nada = ("tipo", "rare_gold", "rare_bronze"), ("clube", 73), ("posicao", "CB"), ("desconhecida",)
    f = Firme()                                              # três dicas: vale na segunda leitura igual e não piora depois
    assert ler(f, 0.0, ouro, nada, cb)[1] is None
    assert ler(f, 0.5, ouro, psg, cb)[1] is None and f.reler(0.5) == 0.0
    c, r = ler(f, 1.0, cb, psg, ouro)
    assert r is c and f.reler(1.0) == float("inf")
    assert ler(f, 3.0, ouro, nada, cb)[1] is c and f.reler(3.0) < 5, "dica saindo da tela não troca a resposta"
    assert ler(f, 3.5, nada, nada, nada)[1] is c and ler(f, 4.0)[1] is c
    assert ler(f, 4.5, ("tipo", "rare_gold"), psg, cb)[1] is c, "dúvida que se resolve não reabre a leitura"
    assert ler(f, 5.0, ouro, ("clube", 21), cb)[1] is None, "dicas novas na mesma pergunta: a resposta antiga some"
    assert ler(f, 5.5, ouro, nada, cb)[1] is None and ler(f, 6.0, ouro, nada, cb)[1] is None, "e o prazo recomeça"
    ler(f, 6.1, ouro, ("clube", 21), cb)
    c, r = ler(f, 6.2, ouro, ("clube", 21), cb)
    assert r is c
    assert ler(f, 7.0, ouro, ("clube", 21), cb, atual=84)[1] is None, "pergunta nova"

    f = Firme()                                              # três dicas paradas na tela: não precisa ler de novo
    ler(f, 0.0)
    c = ler(Firme(), 0.0, ouro, nada, cb)[0]
    assert f.ler(c, 2.0, parada=True) is None, "faltando dica, parada não basta: a que falta pode estar chegando"
    c = ler(Firme(), 0.0, ouro, psg, cb)[0]
    assert f.ler(c, 2.5, parada=True) is c
    quadro = np.zeros((300, 300, 3), np.uint8)
    L = Leitura(dicas=[Dica("clube", 73, 0.9, (100, 150, 30))], recorte=(20, 10, 300, 300))
    mexeu = quadro.copy()
    mexeu[130:190, 90:130] = 200
    assert Firme.paradas(L, quadro, quadro + 4) and not Firme.paradas(L, quadro, mexeu) and not Firme.paradas(L, quadro, None)
    f = Firme()                                              # dica que nunca aparece: responde assim mesmo, depois de insistir
    assert ler(f, 0.0, ouro, cb)[1] is None and ler(f, 0.5, ouro, cb)[1] is None
    c, r = ler(f, 1.3, ouro, cb)
    assert r is c and f.reler(1.3) < 5
    f = Firme()                                              # França/Nova Caledônia trocando de lugar é a mesma leitura
    ler(f, 0.0, ouro, ("nacao", 18, 215), cb)
    c, r = ler(f, 0.5, ouro, ("nacao", 215, 18), cb)
    assert r is c

    # Campo lido duas vezes: a resposta acompanha a leitura usada, em qualquer ordem da tela.
    def clube(valor, conf):
        return Dica("clube", valor, conf, (0, 0, 1))

    for ordem in (1, -1):
        antes, depois = [clube(1, 0.60), clube(21, 0.55)][::ordem], [clube(1, 0.51), clube(21, 0.95)][::ordem]
        f = Firme()
        ler(f, 0.0, *antes, cb)
        c, r = ler(f, 1.3, *antes, cb)
        assert r is c
        assert ler(f, 2.0, *depois, cb)[1] is None, "a outra leitura do campo passou a valer: a resposta some"
        assert ler(f, 2.5, *depois, cb)[1] is None, "e o prazo recomeça"
        c, r = ler(f, 3.3, *depois, cb)
        assert r is c
        assert ler(f, 4.0, clube(1, 0.70), clube(21, 0.80), cb)[1] is c, "só a confiança mudou"
        assert ler(f, 4.5, clube(1, 0.51), cb)[1] is c, "a leitura usada saindo da tela não troca a resposta"
        f, quadro = Firme(), ler(Firme(), 0.0, *antes, cb)[0]     # repetido conta como uma dica só
        assert f.ler(quadro, 0.0, parada=True) is None
        assert f.ler(quadro, 1.3, parada=True) is quadro and f.reler(1.3) < float("inf")

    f = Firme()                                              # dica nova que perde para outra leitura do campo: reabre
    liga = ("liga", 5)
    ler(f, 0.0, clube(1, 0.9), liga, cb)
    c, r = ler(f, 1.3, clube(1, 0.9), liga, cb)
    assert r is c
    assert ler(f, 2.0, clube(1, 0.9), clube(99, 0.55), cb)[1] is None, "o clube 99 é novo na resposta"
    f = Firme()                                              # a nova leitura usada traz o valor antigo como alternativa
    ler(f, 0.0, clube(1, 0.60), clube(21, 0.55), cb)
    c, r = ler(f, 1.3, clube(1, 0.60), clube(21, 0.55), cb)
    assert r is c
    outra = Dica("clube", 21, 0.95, (0, 0, 1), None, [1])
    assert ler(f, 2.0, clube(1, 0.51), outra, cb)[1] is None, "a leitura usada perdeu e continua na tela"
    f = Firme()                                              # confianças quase iguais que se alternam: a resposta sai
    ler(f, 0.0, clube(1, 0.60), clube(21, 0.59), cb)
    ler(f, 0.6, clube(1, 0.60), clube(21, 0.61), cb)
    c, r = ler(f, 1.3, clube(1, 0.60), clube(21, 0.59), cb)
    assert r is c, "passado o prazo, sai uma resposta"

    # Issue #45: a leitura mais fraca de um campo repetido pisca e a leitura usada é a mesma.
    tempos = (0.0, 0.3, 0.6, 0.9, 1.3, 1.6, 1.9, 2.2)        # o prazo de 1,2 s vence em 1.3
    pisca = lambda i: [clube(21, 0.55)] * (i % 2)            # AC-001: some e volta
    muda = lambda i: [clube(21 + i, 0.55)]                   # AC-002: muda de valor
    for fraca in (pisca, muda):
        for parada in (False, True):
            f, r = Firme(), []
            for i, t in enumerate(tempos):
                r.append(f.ler(ler(Firme(), 0.0, clube(1, 0.9), *fraca(i), cb)[0], t, parada))
            assert r[:4] == [None] * 4 and r[4] is not None and all(x is r[4] for x in r[5:])

    def nacao(valor, conf, outra):                           # AC-003: a mesma dúvida em ordem inversa
        return Dica("nacao", valor, conf, (0, 0, 1), None, [outra])
    f = Firme()
    ler(f, 0.0, nacao(18, 0.60, 215), nacao(215, 0.55, 18), cb)
    c, r = ler(f, 1.3, nacao(18, 0.60, 215), nacao(215, 0.55, 18), cb)
    assert r is c
    assert ler(f, 2.0, nacao(18, 0.55, 215), nacao(215, 0.60, 18), cb)[1] is c, "as confianças se inverteram"
    assert ler(f, 2.5, nacao(18, 0.55, 215), nacao(215, 0.60, 18))[1] is c, "e outra dica saiu da tela"

    f = Firme()                                              # AC-004: leitura nova e mais fraca não apaga a resposta
    ler(f, 0.0, clube(1, 0.9), cb)
    c, r = ler(f, 1.3, clube(1, 0.9), cb)
    assert r is c
    assert ler(f, 2.0, clube(1, 0.9), clube(21, 0.55), cb)[1] is c

    f = Firme()                                              # AC-005: a mais forte pisca: a mais fraca não responde
    for i, t in enumerate((0.0, 0.3, 0.6, 0.9, 1.3, 1.6, 1.9, 2.2, 2.5, 2.8, 3.0)):
        assert ler(f, t, clube(1, 0.60), *[clube(21, 0.90)] * (i % 2), cb)[1] is None

    f = Firme()                                              # depois de um pulo, um quadro com os dois clubes não prende a resposta
    ler(f, 0.0, clube(1, 0.9), liga, cb)
    c, r = ler(f, 1.3, clube(1, 0.9), liga, cb)
    assert r is c
    assert ler(f, 2.0, clube(1, 0.9), clube(21, 0.55), liga, cb)[1] is c
    assert ler(f, 2.5, clube(21, 0.95), liga, cb)[1] is None, "o clube antigo saiu: a resposta da carta anterior some"
    c, r = ler(f, 3.0, clube(21, 0.95), liga, cb)
    assert r is c


def testar_circulos():
    """Aba NEXT CARD desenhada com o painel SKIPS dois passos acima, como no iPhone 13 Pro Max."""
    def tela(n):
        img = np.full((1000, 480, 3), (60, 20, 40), np.uint8)
        roxo = (255, 60, 150)
        cv2.rectangle(img, (404, 176), (520, 262), (15, 5, 10), -1)            # painel de canto redondo
        cv2.line(img, (430, 176), (480, 176), roxo, 3)
        cv2.line(img, (400, 206), (400, 226), roxo, 3)
        cv2.line(img, (430, 256), (480, 256), roxo, 3)
        cv2.ellipse(img, (430, 206), (30, 30), 0, 180, 270, roxo, 3, cv2.LINE_AA)
        cv2.ellipse(img, (430, 226), (30, 30), 0, 90, 180, roxo, 3, cv2.LINE_AA)
        for k in range(n):
            cv2.circle(img, (430, 360 + 68 * k), 28, (0, 0, 0), -1)
            cv2.circle(img, (430, 360 + 68 * k), 28, roxo, 3, cv2.LINE_AA)
        return img

    hough = cv2.HoughCircles

    def com(mudar):                                      # candidatos do Hough: [(x, y, r)], x a partir de 68% da largura
        def falso(*a, **k):
            return np.float32([mudar([c for c in hough(*a, **k)[0] if abs(c[0] + 326 - 430) < 6 and c[1] > 320])])
        return falso

    painel = lambda cs: [*cs, (104, 226, 29)]            # o canto do painel, que o Hough às vezes toma por círculo
    destoa = lambda cs: [*cs, (104, 292, 12)]            # raio pequeno demais para o par: já derrubou a leitura
    try:
        for n, mudar in ((3, list), (2, list), (3, painel), (2, painel), (3, destoa)):
            cv2.HoughCircles = com(mudar)
            ys = [round(y) for _, y, _ in Leitor._circulos(tela(n))]
            assert len(ys) == n and all(abs(y - 360 - 68 * k) <= 4 for k, y in enumerate(ys)), (n, mudar, ys)
    finally:
        cv2.HoughCircles = hough


def testar_placar():
    """Textos e posições das telas reais: o placar, o fim da run e a linha de rótulos que travou uma rodada inteira."""
    cx = lambda t, x, y, w=60, h=20: Caixa(x - w / 2, y - h / 2, x + w / 2, y + h / 2, t, 1.0)
    jogo = [cx("CURRENT POINTS", 160, 240, 130), cx("36,895", 180, 270, 100, 30), cx("STREAK", 440, 240), cx("87", 440, 270)]
    fim = [cx("RESULTS", 290, 300), cx("WIN STREAK", 170, 470, 100), cx("87", 170, 500), cx("LTM POINTS", 170, 700), cx("36,895", 480, 700)]
    menu = [cx("BEST STREAK", 130, 420, 100), cx("219", 130, 445)]
    assert Leitor._placar(jogo) == (87, 36895, False)
    assert Leitor._placar([cx("CURRENTPOINTS", 160, 240, 130), cx("①50", 180, 270)])[1] == 50
    assert Leitor._placar(fim) == Leitor._placar(fim[:3]) == (None, None, True) and Leitor._placar(menu) == (None, None, False)
    with tempfile.TemporaryDirectory() as pasta:
        runs = Runs(Path(pasta) / "runs.csv")
        total = lambda: (len(runs.historico()), sum(r["pontos"] for r in runs.historico()))
        L = lambda t: Leitura(**dict(zip(("sequencia", "pontos", "resultado"), Leitor._placar(t))), recorde=Leitor._recorde(t))
        recorde = lambda n: [*fim, cx("PERSONAL BEST", 420, 530, 100), cx(str(n), 520, 530, 40)]
        assert total() == (0, 0) and [runs.ver(L(t)) for t in (fim, jogo)] == [None, None]
        assert runs.ver(L(fim)) is None and total() == (1, 36895), "grava já, mas espera a tela mostrar o recorde"
        f = runs.ver(L(recorde(219)))
        assert (f.sequencia, f.pontos, f.recorde, f.novo_recorde) == (87, 36895, 219, False) and runs.ver(L(recorde(219))) is None
        runs.ver(L(jogo))
        assert not runs.ver(L(recorde(87))).novo_recorde, "igualar não é recorde novo"
        runs.arq.unlink()
        runs.ver(L(jogo))
        assert runs.ver(L(recorde(87))).novo_recorde and total() == (1, 36895)
        runs.ver(L(jogo)), runs.ver(L(fim))
        assert runs.ver(Leitura()).sequencia == 87, "saiu da tela antes de ler o recorde: mostra o resumo mesmo assim"
        # a resposta só explica a derrota se foi dada para a última pergunta
        pergunta = lambda nome: Leitura(ok=True, sequencia=87, pontos=36895, stat="pas", nome=nome)
        carta = Leitura(motivo="sem_pergunta", nome="Bale", sequencia=87, pontos=36895)
        for ultima, vale in (("Suazo", True), ("Nusa", False)):
            c = Conselho(pronto=True, leitura=pergunta("Suazo"))
            runs.ver(c.leitura, c), runs.ver(pergunta(ultima)), runs.ver(carta)
            f = runs.ver(L(recorde(219)))
            assert f.carta is carta and (f.resposta is c) == vale
        # certeza, pulo, risco vencido contra o palpite (saiu 60 com 70% de ser maior que 70), releitura e derrota
        def resposta(seq, veredito, nome, pac):
            return Conselho(pronto=True, veredito=veredito, lado="ACIMA", confianca=0.7, previsao=SimpleNamespace(stat="pac", atual=pac),
                            leitura=Leitura(ok=True, sequencia=seq, pontos=5, stat="pac", nome=nome, stats={"pac": pac}))
        for c in (resposta(9, "ACIMA", "X", 50), resposta(0, "ACIMA", "A", 50), resposta(1, "PULAR", "B", 80), resposta(1, "PULAR", "C", 70),
                  resposta(2, "PULAR", "D", 60), resposta(2, "PULAR", "D", 60)):
            runs.ver(c.leitura, c)
        f = runs.ver(L(recorde(219)))
        assert (f.sequencia, f.certezas, f.pulos, f.riscos, round(f.sufoco, 2)) == (2, 1, 1, 1, 0.3), f
        assert runs.respostas == []
        # arquivo de antes das colunas novas, com uma linha estragada: ganha as colunas sem perder as runs antigas
        from .estatisticas import resumir
        runs.arq.write_text("quando;sequencia;pontos\n2026-12-21T23:51:20;87;36895\nlixo;x;\n", encoding="utf-8")
        assert resumir(runs.historico())["tempo"] == 0 and resumir([])["runs"] == 0
        runs._gravar(Fim(109, 51300, certezas=106, riscos=3, pulos=10, sufoco=0.42, segundos=1026)), runs._gravar(Fim(4, 50, segundos=30))
        s = resumir(runs.historico())
        assert (s["runs"], s["pontos"], s["melhor"], s["pulos"], s["tempo"], s["sufoco"], s["boas"]) == (3, 88245, 109, 10, 1056, 0.42, 2), s
        assert s["estimadas"] == 0 and round(s["media"], 1) == 66.7 and runs.historico()[0]["pulos"] is None
    for n in range(4):                                   # bolinhas do painel SKIPS
        painel = np.zeros((80, 120, 3), np.uint8)
        for k in range(3):
            cv2.circle(painel, (35 + 27 * k, 52), 9, (40, 160, 250), -1 if k < n else 1)
        assert Leitor._pulos(painel, [cx("SKIPS", 60, 20, 62, 22)]) == n
    assert Leitor._pulos(painel, []) is None
    uma = [cx("PAC SHO", 230, 600), cx("PAS", 290, 600, 30), cx("DRI9DEF PHY", 370, 600, 100)]
    duas = [cx("PAC SHO PAS DRI DEF PHY", 150, 600, 200), cx("PAC SHO", 350, 600), cx("DRI9DEF PHY", 450, 600, 90)]
    assert Leitor._linha_rotulos(uma)["n"] == 6 < Leitor._linha_rotulos(duas)["n"]


def testar_captura():
    """A fotografia da tela sai sem as janelas do programa, e um quadro preto não aposenta a captura direta."""
    foto = np.full((40, 60, 3), 200, np.uint8)
    captura._apagar(foto, 100, 50, [(90, 40, 120, 60), (150, 80, 400, 300), (0, 0, 10, 10)])    # canto, canto oposto, fora
    apagado = np.zeros((40, 60), bool)
    apagado[:10, :20] = apagado[30:, 50:] = True
    assert (foto.max(axis=2) == np.where(apagado, 0, 200)).all()
    _testar_janelas_mac()
    if captura.EH_MAC:
        _testar_captura_mac()
    if not captura.EH_WINDOWS:
        return
    import ctypes
    cap = captura.CapturaJanela("x")
    cap._achar = lambda: (ctypes.windll.user32.GetDesktopWindow(), "x")
    cap.sct = SimpleNamespace(grab=lambda r: np.full((r["height"], r["width"], 4), 200, np.uint8))
    aceso = np.full((4, 4, 3), 99, np.uint8)
    guardado, quadros = (captura._printwindow, captura._minhas_janelas), [aceso, None, aceso]    # None: janela toda preta
    captura._printwindow = lambda *a: quadros.pop(0)
    captura._minhas_janelas = lambda: [(10, 10, 60, 60)]                 # a janelinha, por cima da janela do celular
    try:
        assert cap.capturar() is aceso and cap.metodo == "direta"
        foto = cap.capturar()
        assert cap.metodo == "tela" and not foto[10:60, 10:60].any() and foto[60:, 60:].min() == 200, "a janelinha saiu na foto"
        assert cap.capturar() is not None and len(quadros) == 1, "não insiste na direta a cada quadro"
        cap._direta_em = 0.0                                             # passou o prazo
        assert cap.capturar() is aceso and cap.metodo == "direta", "um quadro preto aposentou a captura direta"
    finally:
        captura._printwindow, captura._minhas_janelas = guardado


def _testar_janelas_mac():
    """As regras do macOS com janelas inventadas: rodam em qualquer sistema."""
    eu = os.getpid()

    def janela(numero, pid, dono, nome="", camada=0, alfa=1.0, larg=400, alt=800):
        return {"kCGWindowNumber": numero, "kCGWindowOwnerPID": pid, "kCGWindowOwnerName": dono, "kCGWindowName": nome,
                "kCGWindowLayer": camada, "kCGWindowAlpha": alfa, "kCGWindowBounds": {"X": 10, "Y": 20, "Width": larg, "Height": alt}}

    apps = {1: ("com.apple.ScreenContinuity", "iPhone Mirroring"), 2: ("", "scrcpy"), 3: ("com.apple.finder", "Finder")}
    iphone = janela(11, 1, "iPhone Mirroring", "Видеоповтор iPhone")
    auxiliar = janela(12, 1, "iPhone Mirroring", "aux", larg=200, alt=100)
    android = janela(21, 2, "scrcpy", "SM-G991B", larg=300, alt=600)
    finder = janela(31, 3, "Finder", camada=3, larg=900, alt=900)
    fora = [janela(41, eu, "Python", "HiLo Helper", camada=25), janela(42, 4, "Dock", camada=20),
            janela(43, 4, "Fundo", camada=-1), janela(44, 4, "Invisível", alfa=0.0), janela(45, eu, "Python", "guia")]
    na_tela, todas = [], []
    guardado = {n: getattr(captura, n) for n in ("EH_MAC", "_info_mac", "_app_mac", "_preflight", "_recusada", "_foto_mac")}
    captura.EH_MAC = True
    captura._info_mac = lambda tudo=False: todas if tudo else na_tela
    captura._app_mac = lambda pid: apps.get(pid, ("", ""))
    captura._preflight = lambda: True
    captura._recusada = False
    try:
        na_tela[:] = [*fora, finder, auxiliar, iphone, android]
        assert captura.listar_janelas() == [(31, "Finder"), (12, "aux"), (11, "Видеоповтор iPhone"), (21, "SM-G991B")]
        assert captura._minhas_janelas() == [(10, 20, 410, 820)] * 2, "as janelas do app, em qualquer camada"
        todas[:] = [*na_tela, janela(51, 5, "SemApp")]
        assert [captura.programa(n) for n in (11, 21, 51, 99)] == ["com.apple.screencontinuity", "scrcpy", "semapp", ""]

        cap = captura.CapturaJanela(["AirMirror"])
        assert cap._achar() == (11, "Видеоповтор iPhone"), "pelo programa, e a maior janela dele"
        assert captura.janela_do_celular("android") == (21, "SM-G991B")
        assert captura.CapturaJanela("finder")._achar() == (31, "Finder"), "a janela escolhida à mão ganha"

        gemea = janela(13, 1, "iPhone Mirroring", "Видеоповтор iPhone", larg=200, alt=100)
        na_tela[:] = [gemea, iphone]
        escolhida = captura.CapturaJanela("Видеоповтор iPhone")
        assert escolhida._achar() == (11, "Видеоповтор iPhone"), "de dois títulos iguais, a janela maior"

        pagina = janela(61, 6, "Safari", "AirMirror: baixar", larg=900, alt=900)
        na_tela[:] = [pagina, iphone]
        assert cap._achar() == (61, "AirMirror: baixar"), "o título parecido ganha do programa na tela"
        na_tela[:] = [pagina]
        todas[:] = [pagina, iphone]
        assert cap._achar() == (61, "AirMirror: baixar"), "o título parecido ganha com o celular minimizado"
        na_tela[:] = [*fora, finder, auxiliar, iphone, android]

        foto = np.zeros((300, 200, 3), np.uint8)
        foto[:56] = 230                                  # a barra de título, em 2 pixels por ponto
        assert captura._preta(foto, 2.0), "a barra de título não conta"
        foto[56] = 230
        assert not captura._preta(foto, 2.0)

        # direta e, se ela falha ou sai preta (None), a tela
        captura._foto_mac = lambda cache, numero, caixa, direta: None if direta else (numero, caixa)
        assert cap.capturar() == (11, (10, 20, 400, 800)) and (cap.metodo, cap.erro) == ("tela", "")

        na_tela[:] = [finder]
        todas[:] = [finder, iphone]
        assert cap.capturar() is None and cap.erro == "minimizada"
        todas[:] = [finder, auxiliar]
        assert cap.capturar() is None and cap.erro == "sem_janela", "janela auxiliar escondida não é o celular minimizado"
        na_tela[:] = [iphone]
        captura._preflight = lambda: False
        assert cap.capturar() is None and cap.erro == "sem_permissao" and not captura.tem_permissao()
        captura._preflight = lambda: True

        # o sistema diz que sim, mas o ScreenCaptureKit recusa, na foto direta ou na da tela
        def responde(codigo):
            falha = SimpleNamespace(domain=lambda: captura.RECUSA_SCK[0], code=lambda: codigo)
            return lambda *a: captura._esperar(lambda f: f(None, falha))

        for recusa in (responde(-3801), lambda c, n, caixa, direta: None if direta else responde(-3801)()):
            captura._recusada, cap._direta_em = False, 0.0
            captura._foto_mac = recusa
            assert cap.capturar() is None and cap.erro == "sem_permissao" and not captura.tem_permissao()
        captura._foto_mac = lambda *a: "foto"
        assert cap.capturar() == "foto" and captura.tem_permissao(), "a permissão voltou e o guia não soube"
        captura._foto_mac, cap._direta_em = responde(-3802), 0.0
        try:
            cap.capturar()
        except OSError as e:
            assert type(e) is OSError and captura.tem_permissao(), "outro erro do ScreenCaptureKit não é falta de permissão"
        else:
            raise AssertionError("o erro da foto da tela sumiu")
    finally:
        for nome, valor in guardado.items():
            setattr(captura, nome, valor)


def _testar_captura_mac():
    """No Mac de verdade: o identificador do iPhone Mirroring e a foto da janela de outro processo."""
    plist = Path("/System/Applications/iPhone Mirroring.app/Contents/Info.plist")
    if plist.exists():
        identificador = plistlib.loads(plist.read_bytes())["CFBundleIdentifier"]
        assert identificador.lower() == captura.CELULAR_MAC["iphone"], identificador
    else:
        print("iPhone Mirroring não existe neste Mac: identificador não conferido")
    import ScreenCaptureKit as sck
    assert captura.RECUSA_SCK == (str(sck.SCStreamErrorDomain), sck.SCStreamErrorUserDeclined)
    if not captura.tem_permissao():
        print("captura real: SEM permissão neste Mac")
        return
    import tkinter as tk
    # outro processo: esquerda vermelha, direita azul
    alvo = subprocess.Popen([sys.executable, "-c", (
        "import tkinter as tk\n"
        "r = tk.Tk(); r.title('HiLo alvo'); r.geometry('360x480+200+120')\n"
        "c = tk.Canvas(r, width=360, height=480, highlightthickness=0, bg='#0000ff'); c.pack(fill='both', expand=True)\n"
        "def pintar():\n"
        "    c.delete('all'); c.create_rectangle(0, 0, 180, 2000, fill='#ff0000', width=0); r.after(300, pintar)\n"
        "pintar(); r.lift(); r.update(); r.mainloop()\n")])
    raiz = None
    try:
        def girar(segundos):
            fim = time.monotonic() + segundos
            while time.monotonic() < fim:
                if raiz:
                    raiz.update()
                time.sleep(0.05)

        prazo = time.monotonic() + 30
        while not any(t == "HiLo alvo" for _, t in captura.listar_janelas()):
            assert time.monotonic() < prazo and alvo.poll() is None, captura.listar_janelas()
            girar(0.5)
        cap = captura.CapturaJanela("HiLo alvo")

        def provar(metodo, direta_em, caso):
            """Insiste até as cores baterem: o outro processo pode demorar a se pintar."""
            prazo, ultima, lidas, falha = time.monotonic() + 15, None, [], None
            while time.monotonic() < prazo:
                cap._direta_em = direta_em
                try:
                    img = cap.capturar()
                except Exception as e:           # as imagens abaixo são salvas mesmo assim
                    img, falha = None, e
                if img is not None:
                    ultima, (h, w) = img, img.shape[:2]
                    lidas = [img[int(h * 0.6), x].astype(int) for x in (w // 4, 3 * w // 4)]
                    if cap.metodo == metodo and np.abs(np.array(lidas) - [(0, 0, 255), (255, 0, 0)]).max() < 60:     # BGR
                        print(f"captura real: {caso} {w}x{h}")
                        return
                girar(0.5)
            if ultima is not None:
                cv2.imwrite(str(RECURSOS / "macos-captura.png"), ultima)
            # a tela agora, com as janelas ainda abertas: separa janela que não se pintou de foto errada
            subprocess.run(["screencapture", "-x", str(RECURSOS / "macos-falha.png")], check=False)
            if metodo == "tela":     # o monitor inteiro pelo mesmo filtro: separa recorte no lugar errado de janela excluída
                try:
                    tudo = (0, 0, raiz.winfo_screenwidth(), raiz.winfo_screenheight())
                    cv2.imwrite(str(RECURSOS / "macos-monitor.png"), captura._foto_mac({}, 0, tudo, False))
                except Exception as e:
                    print("sem a foto do monitor:", e)
            raise AssertionError(f"{caso}: veio por {cap.metodo!r}, erro {cap.erro!r}, exceção {falha!r}, "
                                 f"esquerda e direita em BGR {[c.tolist() for c in lidas]}")

        # Só o alvo na tela: um app Tk que já nasce atrás de outro não se pinta no Aqua.
        provar("direta", 0.0, "direta, janela descoberta")
        raiz = tk.Tk()                                   # a janela do próprio teste, verde, por cima do outro
        raiz.title("HiLo por cima")
        raiz.geometry("360x480+200+120")
        raiz.configure(bg="#00ff00")
        raiz.attributes("-topmost", True)

        def coberto() -> bool:
            """Há uma janela nossa à frente do alvo, sobre os dois pontos lidos."""
            janelas = captura._info_mac()                # da frente para trás
            k = next(k for k, j in enumerate(janelas) if j["kCGWindowNumber"] == cap._achar()[0])
            x, y, w, h = captura._caixa(janelas[k])
            na_frente = [captura._caixa(j) for j in janelas[:k]]
            minhas = [(x0, y0, x1, y1) for x0, y0, x1, y1 in captura._minhas_janelas()
                      if (x0, y0, x1 - x0, y1 - y0) in na_frente]
            return all(any(x0 <= px < x1 and y0 <= y + int(h * 0.6) < y1 for x0, y0, x1, y1 in minhas)
                       for px in (x + w // 4, x + 3 * w // 4))

        prazo = time.monotonic() + 10
        while not coberto():
            assert time.monotonic() < prazo, ("a janela verde não cobriu o alvo", captura._minhas_janelas())
            girar(0.5)
        girar(2)
        provar("direta", 0.0, "direta")
        provar("tela", float("inf"), "tela")
    finally:
        alvo.kill()
        if raiz:
            raiz.destroy()


def testar_dicas(leitor):
    """Círculos recortados de prints do jogo (testes/dicas/<campo>-<valor>-<n>.png), lidos como no uso real."""
    banco, falhas = leitor.banco, []

    def ler(rec):
        leitor._memo.clear()
        h, w = rec.shape[:2]
        return leitor._ler_dica(rec, (w / 2, h / 2, max(h, w) / 2), [])

    arquivos = sorted((RECURSOS / "testes" / "dicas").glob("*.png"))
    assert arquivos, "faltam os recortes de testes/dicas"
    de_par = {t for _, matiz in MESMO_DESENHO for t in matiz}
    for arq in arquivos:
        campo, valor, _ = arq.stem.split("-")
        rec, certo = cv2.imread(str(arq)), (campo, int(valor) if valor.isdigit() else valor)
        d = ler(rec)
        if (d.campo, d.valor) != certo or d.conf < leitor.nota_minima or (campo == "clube" or valor in de_par) and d.alternativas:
            falhas.append(f"{arq.name}: leu {d.campo} {d.valor} {d.alternativas}, nota {d.conf:.3f}, 2º {d.segundo}")
        if campo != "clube":                             # bandeiras e cartas parecidas passam do corte por natureza
            continue
        fora = {i: banco.rgba[i] for i, item in enumerate(banco.itens) if item == certo}
        assert fora, (arq.name, "clube que não está na base")
        for i in fora:
            banco.rgba[i] = []                           # sem modelo, a nota é -1
        d = ler(rec)
        if d.campo != "desconhecida":
            falhas.append(f"{arq.name}: sem o clube na base, aceitou {d.campo} {d.valor}, nota {d.conf:.3f}")
        for i, modelos in fora.items():
            banco.rgba[i] = modelos

    # Tipos de mesmo desenho, com a arte da base: a cor separa os dois, mesmo com a carta ainda aparecendo.
    # Ouro e bronze no meio do caminho: dúvida.
    def desenhada(arte, opacidade=1.0):
        cor, _ = banco._escalar(banco._normalizar(arte), 0.66)
        h, w = cor.shape[:2]
        rec = np.full((LADO, LADO, 3), (30, 8, 18), np.float32) * (1 - opacidade)
        y, x = (LADO - h) // 2, (LADO - w) // 2
        rec[y:y + h, x:x + w] += cor * opacidade
        return ler(rec.astype(np.uint8))

    artes = {t: cv2.imread(str(DADOS / "assets" / "tipos" / f"{t}.png"), cv2.IMREAD_UNCHANGED) for t in de_par}
    for certo, arte in artes.items():
        for opacidade in (1.0, 0.8):
            d = desenhada(arte, opacidade)
            assert (d.valor, d.alternativas) == (certo, []), (certo, opacidade, d)
    d = desenhada(cv2.addWeighted(artes["rare_gold"], 0.5, artes["rare_bronze"], 0.5, 0))
    assert {d.valor, *d.alternativas} == {"rare_gold", "rare_bronze"}, d
    leitor._memo.clear()
    todas = [n[:2] for n in banco.identificar(cv2.imread(str(arquivos[0])), pre=len(banco))]
    assert len(todas) == len(set(todas)), "duas referências do mesmo clube viraram dois candidatos"
    assert not falhas, "dicas lidas errado:\n" + "\n".join(falhas)


def testar_leitura():
    aj = Ajudante(carregar_config(RECURSOS / "config.json"))
    aj.recarregar()                                      # as referências que vêm com o app sobrevivem à troca de cartas
    banco, M = aj.leitor.banco, aj.motor
    assert banco.itens.count(("clube", 115841)) == 2, "Lazio: falta o escudo real ou o genérico"
    testar_dicas(aj.leitor)

    # As rodadas da demo, lidas pelo leitor de verdade.
    from .demo import desenhar, rodadas
    for r in rodadas(M):
        cel = cv2.cvtColor(np.asarray(desenhar(r, DADOS / "assets")), cv2.COLOR_RGB2BGR)
        c = aj.analisar(cel)
        lidas = {d.campo: d.valor for d in c.leitura.dicas}
        assert (c.veredito, c.leitura.stat, c.leitura.atual) == (r["veredito"], r["stat"], r["stats"][r["stat"]]), (r, c)
        assert lidas == r["dicas"] and not c.avisos, (r, lidas, c.avisos)

    # A foto da janela no Mac traz a barra de título, clara: a rodada sai igual.
    c = aj.analisar(np.vstack([np.full((28, cel.shape[1], 3), 236, np.uint8), cel]))
    assert (c.veredito, {d.campo: d.valor for d in c.leitura.dicas}, c.avisos) == (r["veredito"], r["dicas"], []), c

    # Espelhamento em tela cheia, fotografado da tela: celular no meio das barras pretas e a janelinha, acesa,
    # colada nele. Apagada da foto, o recorte é só o celular e a rodada sai igual.
    h, w = cel.shape[:2]
    tela = np.zeros((h + 40, w + 1400, 3), np.uint8)
    tela[20:20 + h, 700:700 + w] = cel
    tela[300:710, 300:700] = 245
    c = aj.analisar(captura._apagar(tela, 0, 0, [(300, 300, 700, 710)]))
    x0, _, x1, _ = c.leitura.recorte
    assert 700 <= x0 and x1 <= 700 + w, c.leitura.recorte
    assert (c.veredito, {d.campo: d.valor for d in c.leitura.dicas}) == (r["veredito"], r["dicas"]), c

    # A triagem em bloco tem que dar a mesma nota que a conta original, modelo a modelo.
    rng = np.random.default_rng(0)
    alvo = rng.uniform(0, 255, (LADO_MINI, LADO_MINI, 3)).astype(np.float32)
    frente = rng.random((LADO_MINI, LADO_MINI)) > 0.4
    fundo = np.array([38, 24, 30], np.float32)
    esperado = np.full(len(banco), -1.0)
    for _, _, idx, cor, a in banco.mini:
        for i, c, al in zip(idx, cor, a):
            esperado[i] = max(esperado[i], banco._nota(alvo, [(c, al)], fundo, frente))
    assert np.abs(banco._triagem(banco.mini, alvo, fundo, frente) - esperado).max() < 1e-3

    # Vereditos, com cartas de verdade da base.
    i = next(k for k in range(len(M)) if M.nome[k] == "Richards" and M.val["ovr"][k] == 80 and M.val["phy"][k] == 78)
    real = M.carta(i)

    def aconselhar(stat, atual, dicas):
        L = Leitura(ok=True, stat=stat, atual=atual, nome="Richards", ovr=80, pos=real["pos"], largura=592,
                    dicas=[d if isinstance(d, Dica) else Dica(*d, 0.9, (0, 0, 1)) for d in dicas])
        aj.leitor = SimpleNamespace(ler=lambda _: L)
        return aj.analisar(None)

    from .painel import explicar, frase_avisos, nome_dica
    franca = aj.rotulo("nacao", 18)
    for v, alt in ((18, [215]), (215, [18])):            # bandeiras idênticas: um nome só, e a conta com os dois países
        d = Dica("nacao", v, 0.9, (0, 0, 1), None, alt)
        assert nome_dica(aj, d) == franca and M.prever("pac", 50, {"nacao": [v, *alt]}).n > M.prever("pac", 50, {"nacao": 18}).n
    assert nome_dica(aj, Dica("nacao", 27, 0.9, (0, 0, 1), None, [83])).count(textos.t("ou")) == 1
    olise = [("tipo", "bundesliga_potm"), ("clube", 21), ("posicao", "RW")]
    c = aconselhar("phy", 78, olise)
    assert (c.veredito, c.certeza) == ("ABAIXO", True)
    assert not aconselhar("phy", 73, olise).certeza, "número da tela diferente da base não pode virar certeza"
    sem = aconselhar("phy", 78, [])
    assert not sem.certeza, "sem dicas não pode virar certeza"
    vazia = aconselhar("phy", 78, [("tipo", "bundesliga_potm"), ("clube", 1), ("posicao", "RW")])
    assert vazia.previsao.ignoradas and not vazia.certeza, "dica descartada não pode virar certeza"
    # Campo repetido na ordem de descarte entra uma vez, na primeira posição (a menos confiável).
    rep = M.prever("phy", 78, {"clube": -1, "liga": -1, "nacao": -1},
                   ordem_descarte=["clube", "liga", "clube", "nacao"])
    assert rep.ignoradas == ["clube", "liga", "nacao"] and not rep.usadas, rep

    # Campo lido duas vezes: vale a leitura de maior confiança, em qualquer ordem da tela.
    def lida(campo, valor, conf, alt=()):
        return Dica(campo, valor, conf, (0, 0, 1), None, list(alt))

    forte, fraca, lw = lida("clube", 21, 0.95), lida("clube", 1, 0.51), lida("posicao", "LW", 0.90)
    liga = lida("liga", -1, 0.70)
    for par in ([forte, fraca], [fraca, forte]):
        dupla = aconselhar("phy", 78, [*par, lw])
        assert (dupla.veredito, dupla.certeza, dupla.previsao.usadas.get("clube"), dupla.avisos) == \
            ("PULAR", False, 21, [("aviso.ignoradas", {"campos": ["posicao"]})]), dupla
        # o campo entra na ordem de descarte com a confiança da leitura usada: a liga, mais fraca, sai sozinha
        ordem = aconselhar("phy", 78, [par[0], liga, par[1]]).previsao
        assert (ordem.ignoradas, ordem.usadas) == (["liga"], {"clube": 21}), ordem
        # as alternativas são as da leitura usada
        alt = [lida("clube", d.valor, d.conf, [243 if d.conf > 0.9 else 5]) for d in par]
        so = aconselhar("phy", 78, alt)
        assert (so.previsao.usadas, so.avisos) == ({"clube": [21, 243]}, []), so     # repetido não avisa nada
    empate = aconselhar("phy", 78, [forte, lida("clube", 1, 0.95)])
    assert empate.previsao.usadas == {"clube": 1}, "confianças iguais: vale a última da tela"
    parelho = min((aconselhar("phy", v, [("posicao", "CM")]) for v in range(50, 95)), key=lambda c: c.confianca)
    assert parelho.confianca < 0.60
    favorito = max((aconselhar("phy", v, [("posicao", "CM")]) for v in range(30, 99)),
                   key=lambda c: c.confianca if c.previsao.n_acima and c.previsao.n_abaixo else 0)
    assert favorito.confianca > 0.95
    for x in (sem, vazia, parelho, favorito):                 # por mais provável que seja, dividiu é pular
        assert x.veredito == "PULAR" and x.lado in ("ACIMA", "ABAIXO"), x
    sem_base = aconselhar("phy", 73, olise)                   # todas de um lado, mas a carta da tela não confere com a base
    assert (sem_base.veredito, sem_base.previsao.n_acima * sem_base.previsao.n_abaixo) == (sem_base.lado, 0)
    # maioria de um lado e peso do outro: a frase não pode dizer uma coisa e o palpite outra
    contra = next(x for v in range(50, 95) if (x := aconselhar("phy", v, [("posicao", "CM")]))
                  and (x.previsao.n_acima > x.previsao.n_abaixo) != (x.lado == "ACIMA"))
    # Fim da run: a chance da carta que saiu, e as frases com e sem pulo.
    from .painel import explicar_carta, frase_fim
    fora = next(k for k in range(len(M)) if M.pos[k] == "GK")
    dentro = int(np.flatnonzero(M._mascara(parelho.previsao.usadas) & (M.val["phy"] != parelho.previsao.atual))[0])
    fins = [Fim(87, 36895)]
    for k in (dentro, fora):
        q = M.carta(k)
        fins.append(aj.explicar_fim(Fim(87, 36895, resposta=parelho, carta=Leitura(
            nome=q["nome"], ovr=q["ovr"], pos=q["pos"], stats={s: q[s] for s in ("pac", "sho", "pas", "dri", "def", "phy")}))))
    assert 0 < fins[1].chance < 1 and fins[2].chance is None and explicar_carta(fins[0]) == ""
    antes = textos.idioma
    for idioma in textos.IDIOMAS:
        textos.usar(idioma)
        for f in fins:
            f.sufoco = 0.3
            assert "{" not in explicar_carta(f) + frase_fim(f)
        for n in (None, 0, 1, 2):
            parelho.leitura.pulos = n
            assert "{" not in explicar(parelho)
        for x in (c, sem, vazia, parelho, favorito, sem_base, contra):
            assert "{" not in explicar(x) + frase_avisos(x.avisos)
    textos.usar(antes)


def main() -> int:
    testar_textos()
    testar_mac()
    testar_site()
    testar_novidades()
    testar_rede()
    testar_firme()
    testar_circulos()
    testar_placar()
    testar_captura()
    if (DADOS / "cartas.json").exists() or "--completo" in sys.argv:
        testar_leitura()
        print("tudo certo")
    else:
        print("certo, mas SEM os testes de leitura: falta a base de cartas em", DADOS)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
