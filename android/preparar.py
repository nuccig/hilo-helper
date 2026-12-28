"""Grava em android/gerado/ o que o app Android leva e o que os testes dele comparam: o PC é o oráculo.

    python -m android.preparar          (da raiz do repositório, com a base de cartas em dados/)

Cada grupo é o resultado do leitor de verdade, por etapa, para um erro no Kotlin apontar a etapa.
"""
from __future__ import annotations

import json
import random
import shutil
import zipfile
from dataclasses import asdict
from pathlib import Path
from types import SimpleNamespace

import cv2
import numpy as np
import rapidocr

from hol import captura, dados, testes
from hol.app import Ajudante, Conselho, Firme, carregar_config, por_campo
from hol.demo import desenhar, rodadas
from hol.motor import STATS
from hol.pastas import DADOS, RECURSOS
from hol.visao import LADO, MESMO_DESENHO, Caixa, Dica, Leitor, Leitura

SAIDA = Path(__file__).parent / "gerado"
OURO = SAIDA / "teste" / "ouro"
MODELOS = ("PP-OCRv6_det_small.onnx", "PP-OCRv6_rec_small.onnx")
CANDIDATOS = 8                  # os testes comparam 5; os outros mostram quem poderia trocar de lugar com o 5º


def _nativo(v):
    if isinstance(v, np.generic):
        return v.item()
    raise TypeError(type(v))


def _json(caminho: Path, conteudo):
    caminho.write_text(json.dumps(conteudo, ensure_ascii=False, default=_nativo, allow_nan=False), encoding="utf-8")


def _png(nome: str, img: np.ndarray) -> str:
    assert cv2.imwrite(str(OURO / "img" / nome), img), nome
    return nome


class OcrEspiao:
    """O OCR de verdade, guardando cada leitura sem detecção: a imagem que entrou e o que saiu."""

    def __init__(self, ocr):
        self.ocr, self.lidos = ocr, []

    def __call__(self, img, **opcoes):
        r = self.ocr(img, **opcoes)
        if not opcoes["use_det"]:
            self.lidos.append((img.copy(), str(r.txts[0]).strip(), float(r.scores[0])))
        return r


def _ler_dica(leitor, rec: np.ndarray) -> dict:
    """Como em hol.testes: o círculo é o recorte inteiro."""
    leitor._memo.clear()
    h, w = rec.shape[:2]
    return asdict(leitor._ler_dica(rec, (w / 2, h / 2, max(h, w) / 2), []))


def _notas(leitor, rec: np.ndarray) -> list:
    h, w = rec.shape[:2]
    return leitor.banco.identificar(leitor._recorte_dica(rec, (w / 2, h / 2, max(h, w) / 2)))[:CANDIDATOS]


def recortes(leitor, arquivos: list) -> list:
    banco, saida = leitor.banco, []
    for arq in arquivos:
        campo, valor, _ = arq.stem.split("-")
        rec = cv2.imread(str(arq))
        leitor.ocr.lidos.clear()
        caso = {"nome": arq.stem, "imagem": _png(arq.name, rec), "campo": campo,
                "valor": int(valor) if valor.isdigit() else valor, "parece_texto": bool(leitor._parece_texto(rec)),
                "notas": _notas(leitor, rec), "dica": _ler_dica(leitor, rec)}
        if campo == "clube":
            fora = {i: banco.rgba[i] for i, item in enumerate(banco.itens) if item == (campo, caso["valor"])}
            assert fora, (arq.name, "clube que não está na base")
            for i in fora:
                banco.rgba[i] = []                       # sem modelo, a nota é -1
            caso["sem_clube"] = {"itens": list(fora), "notas": _notas(leitor, rec), "dica": _ler_dica(leitor, rec)}
            for i, modelos in fora.items():
                banco.rgba[i] = modelos
        textos = {(img.shape, img.tobytes()): (img, texto, conf) for img, texto, conf in leitor.ocr.lidos}
        caso["textos"] = [{"imagem": _png(f"texto-{arq.stem}-{n}.png", img), "texto": texto, "conf": conf}
                          for n, (img, texto, conf) in enumerate(textos.values())]
        saida.append(caso)
    assert any(c["campo"] == "posicao" and c["textos"] for c in saida), "nenhum recorte de posição lido pelo OCR"
    return saida


def desenhadas(leitor) -> list:
    """Os tipos de mesmo desenho com a arte da base, como em testar_dicas."""
    banco = leitor.banco
    tipos = sorted({t for _, matiz in MESMO_DESENHO for t in matiz})
    artes = {t: cv2.imread(str(DADOS / "assets" / "tipos" / f"{t}.png"), cv2.IMREAD_UNCHANGED) for t in tipos}

    def caso(nome, arte, opacidade=1.0):
        cor, _ = banco._escalar(banco._normalizar(arte), 0.66)
        h, w = cor.shape[:2]
        rec = np.full((LADO, LADO, 3), (30, 8, 18), np.float32) * (1 - opacidade)
        y, x = (LADO - h) // 2, (LADO - w) // 2
        rec[y:y + h, x:x + w] += cor * opacidade
        rec = rec.astype(np.uint8)
        return {"nome": nome, "imagem": _png(f"{nome}.png", rec), "notas": _notas(leitor, rec), "dica": _ler_dica(leitor, rec)}

    saida = [caso(f"desenhada-{t}-{int(o * 100)}", artes[t], o) for t in tipos for o in (1.0, 0.8)]
    mistura = cv2.addWeighted(artes["rare_gold"], 0.5, artes["rare_bronze"], 0.5, 0)
    saida.append(caso("desenhada-duvida", mistura))
    assert saida[-1]["dica"]["alternativas"], "a mistura deixou de ficar em dúvida"
    return saida


def _previsao(p) -> dict | None:
    if p is None:
        return None
    d = asdict(p)
    del d["exemplos"]                                    # empate de peso: a ordem do numpy não é estável
    return d


def _conselho(c) -> dict:
    return {"pronto": c.pronto, "lado": c.lado, "veredito": c.veredito, "certeza": c.certeza, "confianca": c.confianca,
            "status": c.status, "avisos": c.avisos, "previsao": _previsao(c.previsao)}


def quadros(aj) -> list:
    """As rodadas da demo e a última de novo no meio de barras pretas, como em testar_leitura, e na
    largura de um celular (1080), em que o OCR reduz: o caminho principal do app."""
    telas = [(f"rodada-{n}", cv2.cvtColor(np.asarray(desenhar(r, DADOS / "assets")), cv2.COLOR_RGB2BGR))
             for n, r in enumerate(rodadas(aj.motor))]
    cel = telas[-1][1]
    h, w = cel.shape[:2]
    tela = np.zeros((h + 40, w + 1400, 3), np.uint8)
    tela[20:20 + h, 700:700 + w] = cel
    tela[300:710, 300:700] = 245
    telas.append(("rodada-barras", captura._apagar(tela, 0, 0, [(300, 300, 700, 710)])))
    telas.append(("rodada-celular", cv2.resize(cel, (1080, round(h * 1080 / w)), interpolation=cv2.INTER_CUBIC)))
    saida = []
    for nome, frame in telas:
        aj.leitor._memo.clear()
        c = aj.analisar(frame)
        x0, y0, x1, y1 = c.leitura.recorte
        assert c.pronto and c.leitura.dicas and not c.avisos, (nome, c)
        assert nome != "rodada-celular" or x1 - x0 > aj.leitor.largura_ocr, (nome, "o OCR não reduziu")
        saida.append({"nome": nome, "imagem": _png(f"{nome}.png", frame), "circulos": Leitor._circulos(frame[y0:y1, x0:x1]),
                      "leitura": asdict(c.leitura), "conselho": _conselho(c)})
    return saida


def leituras(leitor, rodada: dict) -> list:
    """Leitor._texto nos caminhos que as rodadas não passam, sobre a tela de uma delas."""
    x0, y0, x1, y1 = rodada["leitura"]["recorte"]
    tela = cv2.imread(str(OURO / "img" / rodada["imagem"]))[y0:y1, x0:x1]
    tira = tela[:60]
    largura_do_app, saida = leitor.largura_ocr, []
    casos = (("tira-larga", tira, largura_do_app),
             ("reducao", tela, 400),
             ("em-pe", cv2.rotate(tira, cv2.ROTATE_90_CLOCKWISE), 60),
             ("grande", np.vstack([tela, tela]), 800))
    try:
        for nome, img, largura in casos:
            leitor.largura_ocr = largura
            caixas = leitor._texto(img)
            assert caixas, (nome, "nenhuma caixa")
            h, w = img.shape[:2]
            f = min(2.0, largura / w)
            f = 1.0 if 1 <= f <= 1.15 else f
            exercitado = {"tira-larga": w / h > 8,                   # faixas pretas
                          "reducao": f < 1,                          # INTER_AREA
                          "em-pe": any(c.y1 - c.y0 >= 1.5 * (c.x1 - c.x0) for c in caixas),       # rot90
                          "grande": max(h, w) * f > 2000}[nome]      # reduce_max_side
            assert exercitado, (nome, "o caso não passou pelo caminho dele")
            saida.append({"nome": nome, "imagem": _png(f"ocr-{nome}.png", img), "largura": largura,
                          "caixas": [asdict(c) for c in caixas]})
    finally:
        leitor.largura_ocr = largura_do_app
    return saida


def placar() -> list:
    """Os textos de testar_placar, pelas três funções que leem só as caixas."""
    cx = lambda t, x, y, w=60, h=20: Caixa(x - w / 2, y - h / 2, x + w / 2, y + h / 2, t, 1.0)
    jogo = [cx("CURRENT POINTS", 160, 240, 130), cx("36,895", 180, 270, 100, 30), cx("STREAK", 440, 240), cx("87", 440, 270)]
    fim = [cx("RESULTS", 290, 300), cx("WIN STREAK", 170, 470, 100), cx("87", 170, 500), cx("LTM POINTS", 170, 700),
           cx("36,895", 480, 700)]
    recorde = lambda n: [*fim, cx("PERSONAL BEST", 420, 530, 100), cx(str(n), 520, 530, 40)]
    casos = {"jogo": jogo, "circulado": [cx("CURRENTPOINTS", 160, 240, 130), cx("①50", 180, 270)],
             "fim": fim, "fim-parcial": fim[:3], "menu": [cx("BEST STREAK", 130, 420, 100), cx("219", 130, 445)],
             "recorde-219": recorde(219), "recorde-87": recorde(87),
             "linha-uma": [cx("PAC SHO", 230, 600), cx("PAS", 290, 600, 30), cx("DRI9DEF PHY", 370, 600, 100)],
             "linha-duas": [cx("PAC SHO PAS DRI DEF PHY", 150, 600, 200), cx("PAC SHO", 350, 600), cx("DRI9DEF PHY", 450, 600, 90)]}
    saida = []
    for nome, caixas in casos.items():
        linha = Leitor._linha_rotulos(caixas)
        if linha:
            linha["caixas"] = [caixas.index(c) for c in linha["caixas"]]
        saida.append({"nome": nome, "caixas": [asdict(c) for c in caixas], "placar": Leitor._placar(caixas),
                      "recorde": Leitor._recorde(caixas), "linha_rotulos": linha})
    return saida


def pulos() -> list:
    """As bolinhas do painel SKIPS de testar_placar, e o painel que não apareceu."""
    skips = Caixa(29, 9, 91, 31, "SKIPS", 1.0)
    saida = []
    for nome, acesas, caixas in [*((f"pulos-{n}", n, [skips]) for n in range(4)), ("pulos-sem-painel", 0, [])]:
        img = np.zeros((80, 120, 3), np.uint8)
        for k in range(3):
            cv2.circle(img, (35 + 27 * k, 52), 9, (40, 160, 250), -1 if k < acesas else 1)
        saida.append({"nome": nome, "imagem": _png(f"{nome}.png", img), "caixas": [asdict(c) for c in caixas],
                      "pulos": Leitor._pulos(img, caixas)})
    return saida


def circulos() -> list:
    """As telas de testar_circulos, com os candidatos do Hough que cada caso entrega a _circulos."""
    def tela(n):
        img = np.full((1000, 480, 3), (60, 20, 40), np.uint8)
        roxo = (255, 60, 150)
        cv2.rectangle(img, (404, 176), (520, 262), (15, 5, 10), -1)
        cv2.line(img, (430, 176), (480, 176), roxo, 3)
        cv2.line(img, (400, 206), (400, 226), roxo, 3)
        cv2.line(img, (430, 256), (480, 256), roxo, 3)
        cv2.ellipse(img, (430, 206), (30, 30), 0, 180, 270, roxo, 3, cv2.LINE_AA)
        cv2.ellipse(img, (430, 226), (30, 30), 0, 90, 180, roxo, 3, cv2.LINE_AA)
        for k in range(n):
            cv2.circle(img, (430, 360 + 68 * k), 28, (0, 0, 0), -1)
            cv2.circle(img, (430, 360 + 68 * k), 28, roxo, 3, cv2.LINE_AA)
        return img

    hough, saida = cv2.HoughCircles, []
    casos = (("tres", 3, None), ("duas", 2, None), ("tres-painel", 3, (104, 226, 29)),
             ("duas-painel", 2, (104, 226, 29)), ("tres-destoa", 3, (104, 292, 12)))
    try:
        for nome, n, extra in casos:
            usados = []

            def falso(*a, **k):
                cs = [c for c in hough(*a, **k)[0] if abs(c[0] + 326 - 430) < 6 and c[1] > 320]
                usados[:] = np.float32([cs + ([extra] if extra else [])]).tolist()[0]
                return np.float32([usados])

            img = tela(n)
            cv2.HoughCircles = falso
            achados = Leitor._circulos(img)
            cv2.HoughCircles = hough
            assert len(achados) == n, (nome, achados)
            saida.append({"nome": nome, "imagem": _png(f"circulos-{nome}.png", img), "candidatos": usados,
                          "circulos": achados, "circulos_sem_injecao": Leitor._circulos(img)})
    finally:
        cv2.HoughCircles = hough
    return saida


def _amostra(M, n: int = 60) -> list:
    elegiveis = np.flatnonzero(M.elegivel)
    return [M.carta(int(i)) for i in elegiveis[::max(1, len(elegiveis) // n)]]


def prever(M) -> list:
    saida, amostra = [], _amostra(M)

    def caso(stat, atual, dicas, ordem=None, excluir=None):
        saida.append({"stat": stat, "atual": atual, "dicas": dicas, "ordem_descarte": ordem, "excluir_id": excluir,
                      "previsao": _previsao(M.prever(stat, atual, dicas, ordem, excluir))})

    for k, c in enumerate(amostra):
        outra = amostra[(k + 7) % len(amostra)]
        stat = STATS[k % len(STATS)]
        todas = {"tipo": c["tipo"], "clube": c["clube"], "liga": c["liga"], "nacao": c["nacao"], "posicao": c["pos"]}
        excluir = c["id"] if k % 2 else None
        for dicas in ({}, {"posicao": c["pos"]}, {"tipo": c["tipo"]}, {"clube": c["clube"]},
                      {"liga": c["liga"], "nacao": c["nacao"]}, todas,
                      {"nacao": [c["nacao"], outra["nacao"]], "posicao": [c["pos"], outra["pos"]]}):
            caso(stat, c[stat], dicas, None, excluir)
        caso(stat, c[stat], {**todas, "clube": 1}, ["clube", "nacao"], excluir)          # nenhum clube 1: descarta
        caso(stat, c[stat] + 3, {**todas, "tipo": "tipo_que_nao_existe"}, ["posicao", "tipo"])
    usou = lambda c: c["previsao"]["usadas"]
    for rotulo, serve in (("valor único", lambda c: any(not isinstance(v, list) for v in usou(c).values())),
                          ("lista", lambda c: any(isinstance(v, list) for v in usou(c).values())),
                          ("dica descartada", lambda c: c["previsao"]["ignoradas"]),
                          ("sem dica", lambda c: not c["dicas"]),
                          ("empate", lambda c: c["previsao"]["empates"] > 0),
                          ("uma carta só", lambda c: c["previsao"]["unica"])):
        assert any(serve(c) for c in saida), f"a grade de prever ficou sem caso de {rotulo}"
    return saida


def identificar(M) -> list:
    saida = []
    for c in _amostra(M):
        nome, ovr, pos = c["nome"], c["ovr"], c["pos"]
        stats = {s: c[s] for s in STATS if s != "ovr"}
        for args in ((nome, ovr, pos, stats), (nome, None, None, None), (nome.upper(), ovr, None, None),
                     (nome[-5:], ovr, pos, None), (nome[:5], None, pos, stats), (None, ovr, pos, stats),
                     (None, ovr, pos, {**stats, "pac": stats["pac"] + 1}), (nome, ovr + 1, pos, None), (None, ovr, pos, None)):
            i = M.identificar(*args)
            saida.append({"nome": args[0], "ovr": args[1], "pos": args[2], "stats": args[3],
                          "id": None if i is None else str(M.id[i])})
    assert any(c["id"] is None for c in saida) and any(c["id"] for c in saida)
    return saida


def analisar(aj) -> list:
    """Ajudante.analisar com a leitura pronta, com as cartas de testar_leitura."""
    M = aj.motor
    i = next(k for k in range(len(M)) if M.nome[k] == "Richards" and M.val["ovr"][k] == 80 and M.val["phy"][k] == 78)
    real = M.carta(i)
    saida = []

    def caso(rotulo, dicas, atual=78, **outros):
        campos = {"ok": True, "stat": "phy", "atual": atual, "nome": "Richards", "ovr": 80, "pos": real["pos"], "largura": 592,
                  "dicas": [Dica(c, v, *(resto or [0.9]), (0, 0, 1)) if len(resto) < 2
                            else Dica(c, v, resto[0], (0, 0, 1), None, resto[1]) for c, v, *resto in dicas], **outros}
        L = Leitura(**campos)
        aj.leitor = SimpleNamespace(ler=lambda _: L)
        c = aj.analisar(None)
        saida.append({"nome": rotulo, "leitura": asdict(L), "conselho": _conselho(c)})
        return c

    leitor = aj.leitor
    olise = [("tipo", "bundesliga_potm"), ("clube", 21), ("posicao", "RW")]
    caso("certeza", olise)
    caso("numero-diferente-da-base", olise, 73)
    caso("sem-dica", [])
    caso("dica-descartada", [("tipo", "bundesliga_potm"), ("clube", 1), ("posicao", "RW")])
    caso("descarte-por-nota", [("posicao", "RW", 0.9), ("clube", 1, 0.8), ("nacao", 999999, 0.6)])
    caso("desconhecida", [("desconhecida", None, 0.2), ("clube", 21)])
    caso("alternativas", [("nacao", 18, 0.9, [215]), ("posicao", "CM")])
    caso("janela-pequena", olise, largura=400)
    caso("sem-largura", olise, largura=0)
    caso("numero-da-base", olise, None)
    caso("sem-numero", olise, None, nome="Ninguem Assim", ovr=None, pos=None)
    caso("nao-leu", [], None, ok=False, motivo="procurando")
    stats = {s: real[s] for s in STATS if s != "ovr"}
    caso("com-numeros", olise, stats=stats)
    for v in range(50, 95):
        caso(f"cm-{v}", [("posicao", "CM")], v)
    # Campo lido duas vezes, como em testar_leitura: vale a leitura mais confiável, em qualquer ordem da tela.
    forte, fraca, lw = ("clube", 21, 0.95), ("clube", 1, 0.51), ("posicao", "LW", 0.9)
    for n, par in enumerate(([forte, fraca], [fraca, forte])):
        caso(f"repetido-{n}", [*par, lw])
        caso(f"repetido-descarte-{n}", [par[0], ("liga", -1, 0.7), par[1]])
        caso(f"repetido-alternativas-{n}", [(*d, [243 if d[2] > 0.9 else 5]) for d in par])
    caso("repetido-empate", [forte, ("clube", 1, 0.95)])
    aj.leitor = leitor
    prontos = [c["conselho"] for c in saida if c["conselho"]["pronto"]]
    assert any(c["certeza"] for c in prontos) and any(c["previsao"]["ignoradas"] for c in prontos)
    assert any(c["veredito"] == "PULAR" for c in prontos) and any(not c["leitura"]["dicas"] for c in saida)
    mais_fraca_por_ultimo = []                          # (leitura mais confiável, o que a conta usou)
    for c in saida:
        clubes = [d for d in c["leitura"]["dicas"] if d["campo"] == "clube"]
        if len(clubes) > 1 and clubes[-1]["conf"] < max(d["conf"] for d in clubes):
            melhor = max(clubes, key=lambda d: d["conf"])
            valor = [melhor["valor"], *melhor["alternativas"]] if melhor["alternativas"] else melhor["valor"]
            mais_fraca_por_ultimo.append((valor, c["conselho"]["previsao"]["usadas"].get("clube")))
    assert mais_fraca_por_ultimo and all(v == usado for v, usado in mais_fraca_por_ultimo), mais_fraca_por_ultimo
    return saida


class FirmeAnotado(Firme):
    """O Firme do PC, anotando cada leitura: o que entrou, qual passo virou a resposta e quando reler."""
    feitos: list                                        # os de uma rodada de testar_firme

    def __init__(self):
        self.passos = []
        super().__init__()
        self.feitos.append(self)

    def recomecar(self, agora: float):
        super().recomecar(agora)
        self.aceito = None

    def ler(self, c, agora: float, parada: bool = False):
        r = super().ler(c, agora, parada)
        if r is not None and self.aceito is None:       # pelo passo: o mesmo Conselho pode entrar duas vezes
            self.aceito = len(self.passos)
        reler = self.reler(agora)
        self.passos.append({"hora": agora, "parada": parada, "pergunta": [c.previsao.stat, c.previsao.atual],
                            "dicas": [asdict(d) for d in c.leitura.dicas], "resposta": self.aceito,
                            "reler": "nunca" if reler == float("inf") else reler})
        return r


def _sorteio(rng: random.Random) -> FirmeAnotado:
    """Uma rodada sorteada: um quadro que fica na tela tempo bastante para valer, e que muda aos poucos."""
    valores = {"tipo": ["rare_gold", "rare_bronze"], "clube": [1, 21, 99], "liga": [5, 16], "nacao": [18, 215],
               "posicao": ["CB", "RW"]}

    def dica(campo=None):
        campo = campo or rng.choice(list(valores))
        valor, outro = rng.sample(valores[campo], 2)
        return Dica(campo, valor, rng.choice((0.51, 0.55, 0.60, 0.90, 0.95)), (0, 0, 1), None,
                    [outro] if rng.random() < 0.25 else [])

    def novo_quadro():
        q = [dica(c) for c in rng.sample(list(valores), 3)]
        if rng.random() < 0.6:
            q[rng.randrange(3)] = dica(q[0].campo)      # campo repetido (ou o mesmo campo trocado)
        return q

    f, base, atual, agora, quadro, parada = FirmeAnotado(), novo_quadro(), 45, 0.0, [], False
    for _ in range(14):
        sorte = rng.random()
        if not quadro or sorte >= 0.35:                 # abaixo disso: o quadro anterior de novo
            mudanca = rng.random()
            if mudanca < 0.05:
                atual = 129 - atual                     # pergunta nova (45 ou 84)
            elif mudanca < 0.10:
                base = novo_quadro()                    # pulo: dicas novas na mesma pergunta
            elif mudanca < 0.17:
                base = [*base, dica(rng.choice(base).campo)] if len(base) < 5 else base[1:]
            quadro = list(base)
            i = rng.randrange(len(quadro))
            d, efeito = quadro[i], rng.random()
            if efeito < 0.12:
                del quadro[i]                           # dica que sai; volta no quadro seguinte
            elif efeito < 0.30:                         # só a confiança: inclui o empate e a inversão
                quadro[i] = Dica(d.campo, d.valor, rng.choice((0.51, 0.55, 0.60, 0.90, 0.95)), d.circulo, None, d.alternativas)
            elif efeito < 0.40 and d.alternativas:      # a mesma dúvida em ordem trocada
                quadro[i] = Dica(d.campo, d.alternativas[0], d.conf, d.circulo, None, [d.valor])
            elif efeito < 0.50:
                quadro[i] = dica(d.campo)               # a leitura muda de valor
            elif efeito < 0.57:
                quadro.insert(i, Dica("desconhecida", None, 0.2, (0, 0, 1)))
            elif efeito < 0.62:
                rng.shuffle(quadro)
            parada = rng.random() < 0.15
        agora += rng.choice((0.1, 0.3, 0.5, 0.7, 1.3))
        f.ler(Conselho(pronto=True, previsao=SimpleNamespace(stat="def", atual=atual), leitura=Leitura(dicas=quadro)),
              agora, parada)
    return f


def firme() -> list:
    """Sequências de leituras com a resposta do PC a cada passo: as de testar_firme e as sorteadas (semente fixa)."""
    FirmeAnotado.feitos = []
    original = testes.Firme
    testes.Firme = FirmeAnotado
    try:
        testes.testar_firme()
    finally:
        testes.Firme = original
    escritas = [f for f in FirmeAnotado.feitos if len(f.passos) > 1]     # as de um passo só montam um Conselho
    rng = random.Random(47)
    grupos = {"testar_firme": escritas, "sorteio": [_sorteio(rng) for _ in range(200)]}
    assert all(grupos.values()), "o grupo firme ficou sem uma das origens"
    saida = [{"nome": f"{origem}-{n}", "passos": f.passos} for origem, fs in grupos.items() for n, f in enumerate(fs)]

    def lidas(p):
        return [Dica(**d) for d in p["dicas"]]

    def repetido(p):
        campos = [d["campo"] for d in p["dicas"] if d["campo"] != "desconhecida"]
        return len(campos) > len(set(campos))

    pares = [(a, b) for s in saida for a, b in zip(s["passos"], s["passos"][1:])
             if a["resposta"] is not None and a["pergunta"] == b["pergunta"]]
    assert any(repetido(p) and p["resposta"] is not None for s in saida for p in s["passos"]), \
        "firme sem resposta com campo repetido"
    assert any(repetido(b) and b["resposta"] != a["resposta"] for a, b in pares), \
        "firme sem resposta que reabre com campo repetido"
    assert any(repetido(b) and b["resposta"] == a["resposta"] and Firme.dicas(lidas(a)) != Firme.dicas(lidas(b))
               and Firme.dicas(por_campo(lidas(a)).values()) == Firme.dicas(por_campo(lidas(b)).values())
               for a, b in pares), "firme sem resposta que fica quando a leitura fraca muda"
    return saida


def main():
    shutil.rmtree(SAIDA, ignore_errors=True)
    (OURO / "img").mkdir(parents=True)
    modelos = SAIDA / "app" / "modelos"
    modelos.mkdir(parents=True)

    aj = Ajudante(carregar_config(RECURSOS / "config.json"))
    leitor = aj.leitor
    leitor.ocr = OcrEspiao(leitor.ocr)
    for m in MODELOS:
        shutil.copy(Path(rapidocr.__file__).parent / "models" / m, modelos / m)
    dados.empacotar(SAIDA / "teste")

    arquivos = sorted((RECURSOS / "testes" / "dicas").glob("*.png"))
    assert arquivos, "faltam os recortes de testes/dicas"
    telas = quadros(aj)
    grupos = {"recortes": recortes(leitor, arquivos), "desenhadas": desenhadas(leitor),
              "banco": [{"campo": c, "valor": v} for c, v in leitor.banco.itens],     # a ordem da carga
              "rodadas": telas, "ocr": leituras(leitor, telas[0]), "placar": placar(), "pulos": pulos(), "circulos": circulos(),
              "prever": prever(aj.motor), "identificar": identificar(aj.motor), "analisar": analisar(aj),
              "firme": firme()}
    for nome, casos in grupos.items():
        _json(OURO / f"{nome}.json", casos)
    contagem = {n: len(c) for n, c in grupos.items()}
    contagem["recortes"] = len(arquivos)
    with zipfile.ZipFile(SAIDA / "teste" / "cards.zip") as z:
        no_pacote = sum(n.startswith("assets/") and n.endswith(".png") for n in z.namelist())
    _json(OURO / "manifesto.json", {"grupos": contagem, "imagens": len(list((OURO / "img").glob("*.png"))),
                                    "cartas_imagens": no_pacote,
                                    "config": {k: aj.cfg[k] for k in ("leitura", "pesos")},     # o que o PC usou
                                    "alfabeto": len(leitor.ocr.ocr.text_rec.postprocess_op.character)})
    print("golden:", ", ".join(f"{n} {q}" for n, q in contagem.items()))


if __name__ == "__main__":
    main()
