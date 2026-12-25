"""Formas de pegar a imagem do celular espelhado.

- janela: fotografa a área da janela de espelhamento (scrcpy, AirPlay etc.) pelo título.
- adb:    pede o print direto ao Android (não depende de janela, um pouco mais lento).
- regiao: fotografa um retângulo fixo da tela.

Cada captura tem capturar() -> imagem ou None; no segundo caso, `erro` traz o código do estado
("estado.<erro>" nos textos) e `detalhe` a mensagem técnica. Para outro sistema, basta uma classe assim.
"""
from __future__ import annotations

import logging
import os
import subprocess
import sys
import threading
import time

import cv2
import numpy as np

EH_WINDOWS = sys.platform.startswith("win")
EH_MAC = sys.platform == "darwin"
# o programa que espelha cada celular, como programa() o devolve. O título da janela muda com o idioma do Mac.
CELULAR_MAC = {"iphone": "com.apple.screencontinuity", "android": "scrcpy"}
# (domínio, SCStreamErrorUserDeclined): a resposta do ScreenCaptureKit a quem não deu a permissão de gravação
RECUSA_SCK = ("com.apple.ScreenCaptureKit.SCStreamErrorDomain", -3801)
_recusada = False          # houve essa recusa e nenhuma foto saiu depois: a consulta do sistema ainda pode dizer que sim
log = logging.getLogger("hol")


def _preparar_dpi():
    """Sem isso o Windows devolve coordenadas 'escaladas' e o recorte sai torto."""
    if not EH_WINDOWS:
        return
    import ctypes
    try:
        ctypes.windll.shcore.SetProcessDpiAwareness(2)
    except Exception:
        try:
            ctypes.windll.user32.SetProcessDPIAware()
        except Exception:
            pass


def _info_mac(todas: bool = False) -> list:
    """Dicionários do CGWindowListCopyWindowInfo, da frente para trás. `todas` inclui as que estão fora da tela."""
    import objc
    import Quartz
    with objc.autorelease_pool():
        opcao = Quartz.kCGWindowListOptionAll if todas else Quartz.kCGWindowListOptionOnScreenOnly
        opcao |= Quartz.kCGWindowListExcludeDesktopElements
        return list(Quartz.CGWindowListCopyWindowInfo(opcao, Quartz.kCGNullWindowID) or [])


def _de_outros(info: list, eu: int) -> list:
    """[(id, titulo, dicionário)] das janelas de outros programas. Da camada 20 para cima é Dock e barra de menus.
    Sem a permissão de gravação o sistema não dá o título: vale o nome do programa."""
    return [(j["kCGWindowNumber"], str(j.get("kCGWindowName") or j.get("kCGWindowOwnerName") or ""), j) for j in info
            if 0 <= j.get("kCGWindowLayer", -1) < 20 and j.get("kCGWindowAlpha", 0) > 0 and j.get("kCGWindowOwnerPID") != eu]


def _caixa(j: dict) -> tuple:
    """(x, y, largura, altura) em pontos."""
    b = j["kCGWindowBounds"]
    return int(b["X"]), int(b["Y"]), int(b["Width"]), int(b["Height"])


def _app_mac(pid: int) -> tuple:
    """(identificador, nome do executável) do processo; vazios se o sistema não o tiver como programa."""
    import objc
    from AppKit import NSRunningApplication
    with objc.autorelease_pool():
        app = NSRunningApplication.runningApplicationWithProcessIdentifier_(pid)
        if app is None:
            return "", ""
        exe = app.executableURL()
        return str(app.bundleIdentifier() or ""), str(exe.lastPathComponent()) if exe else ""


def _programa_mac(j: dict) -> str:
    pacote, exe = _app_mac(j["kCGWindowOwnerPID"])
    return str(pacote or exe or j.get("kCGWindowOwnerName") or "").lower()


def _area(janela: tuple) -> int:
    """De um (id, titulo, dicionário)."""
    _, _, w, h = _caixa(janela[2])
    return w * h


def _do_celular_mac(info: list, qual: str = "") -> tuple | None:
    """A maior janela do programa de espelhamento: ele pode ter janelas auxiliares."""
    alvos = [CELULAR_MAC[qual]] if qual else list(CELULAR_MAC.values())
    achadas = [a for a in _de_outros(info, os.getpid()) if _programa_mac(a[2]) in alvos]
    return max(achadas, key=_area)[:2] if achadas else None


def janela_do_celular(qual: str = "") -> tuple | None:
    """(id, titulo) da janela de espelhamento do "iphone", do "android" ou de qualquer um. Só no macOS."""
    return _do_celular_mac(_info_mac(), qual) if EH_MAC else None


def _celular_aberto() -> bool:
    """O programa de espelhamento tem janela, mesmo fora da tela (minimizada ou em outra Mesa).
    O tamanho mínimo deixa de lado as janelas escondidas que o programa cria."""
    return bool(_do_celular_mac([j for j in _info_mac(True) if _caixa(j)[2] >= 120 and _caixa(j)[3] >= 200]))


def tem_permissao() -> bool:
    """Dá para gravar a tela? A consulta do sistema, a menos que o ScreenCaptureKit tenha acabado de recusar."""
    return not _recusada and _preflight()


def _preflight() -> bool:
    """O que o macOS responde. Só consulta: nunca abre a pergunta do sistema."""
    if not EH_MAC:
        return True
    import Quartz
    return bool(Quartz.CGPreflightScreenCaptureAccess())


def pedir_permissao():
    """A pergunta do sistema só aparece uma vez; por isso abre também o ajuste."""
    if not EH_MAC:
        return
    import Quartz
    Quartz.CGRequestScreenCaptureAccess()
    subprocess.run(["open", "x-apple.systempreferences:com.apple.preference.security?Privacy_ScreenCapture"], check=False)


def listar_janelas() -> list:
    """[(hwnd, titulo)] das janelas visíveis com título, menos as deste programa."""
    if EH_MAC:
        return [(n, t) for n, t, _ in _de_outros(_info_mac(), os.getpid()) if t]
    if not EH_WINDOWS:
        return []
    import ctypes
    from ctypes import wintypes
    user32 = ctypes.windll.user32
    saida = []
    PROTO = ctypes.WINFUNCTYPE(wintypes.BOOL, wintypes.HWND, wintypes.LPARAM)

    def cb(hwnd, _):
        pid, oculta = wintypes.DWORD(), ctypes.c_int()
        user32.GetWindowThreadProcessId(hwnd, ctypes.byref(pid))
        # apps da Store suspensos continuam "visíveis", mas ocultos pelo sistema (14 = DWMWA_CLOAKED)
        ctypes.windll.dwmapi.DwmGetWindowAttribute(wintypes.HWND(hwnd), 14, ctypes.byref(oculta), 4)
        if user32.IsWindowVisible(hwnd) and pid.value != os.getpid() and not oculta.value:
            n = user32.GetWindowTextLengthW(hwnd)
            if n > 0:
                buf = ctypes.create_unicode_buffer(n + 1)
                user32.GetWindowTextW(hwnd, buf, n + 1)
                saida.append((hwnd, buf.value))
        return True

    user32.EnumWindows(PROTO(cb), 0)
    return saida


def _minhas_janelas() -> list:
    """[(x0, y0, x1, y1)] na tela das janelas visíveis deste programa. A janelinha fica por cima de tudo:
    na fotografia da tela ela sai junto com o celular."""
    if EH_MAC:                                               # em pontos, e em qualquer camada
        caixas = [_caixa(j) for j in _info_mac() if j.get("kCGWindowOwnerPID") == os.getpid()]
        return [(x, y, x + w, y + h) for x, y, w, h in caixas]
    if not EH_WINDOWS:
        return []
    import ctypes
    from ctypes import wintypes
    user32 = ctypes.windll.user32
    saida = []
    PROTO = ctypes.WINFUNCTYPE(wintypes.BOOL, wintypes.HWND, wintypes.LPARAM)

    def cb(hwnd, _):
        pid, rc = wintypes.DWORD(), wintypes.RECT()
        user32.GetWindowThreadProcessId(hwnd, ctypes.byref(pid))
        if pid.value == os.getpid() and user32.IsWindowVisible(hwnd) and not user32.IsIconic(hwnd):
            # 9 = DWMWA_EXTENDED_FRAME_BOUNDS: o que se vê da janela, sem a borda invisível de redimensionar
            if ctypes.windll.dwmapi.DwmGetWindowAttribute(wintypes.HWND(hwnd), 9, ctypes.byref(rc), ctypes.sizeof(rc)):
                user32.GetWindowRect(hwnd, ctypes.byref(rc))
            saida.append((rc.left, rc.top, rc.right, rc.bottom))
        return True

    user32.EnumWindows(PROTO(cb), 0)
    return saida


def _apagar(img: np.ndarray, x: int, y: int, janelas: list) -> np.ndarray:
    """Pinta de preto, na fotografia da tela que começa em (x, y), as janelas dadas em coordenadas da tela.
    Acesa e colada no celular (espelhamento em tela cheia, com barras pretas), a janelinha entrava no recorte
    da tela do jogo e as dicas deixavam de ser lidas."""
    for x0, y0, x1, y1 in janelas:
        img[max(0, y0 - y):max(0, y1 - y), max(0, x0 - x):max(0, x1 - x)] = 0
    return img


def programa(hwnd) -> str:
    """Nome do executável dono da janela ("scrcpy.exe"), ou "" se o sistema não deixar ver.
    No macOS, o identificador do programa; sem ele, o nome do executável."""
    if EH_MAC:
        j = next((j for j in _info_mac(True) if j["kCGWindowNumber"] == hwnd), None)
        return _programa_mac(j) if j else ""
    import ctypes
    from ctypes import wintypes
    k32, pid = ctypes.WinDLL("kernel32"), wintypes.DWORD()
    k32.OpenProcess.restype = wintypes.HANDLE
    ctypes.windll.user32.GetWindowThreadProcessId(wintypes.HWND(hwnd), ctypes.byref(pid))
    alca = k32.OpenProcess(0x1000, False, pid.value)          # PROCESS_QUERY_LIMITED_INFORMATION
    if not alca:
        return ""
    buf, n = ctypes.create_unicode_buffer(1024), wintypes.DWORD(1024)
    ok = k32.QueryFullProcessImageNameW(wintypes.HANDLE(alca), 0, buf, ctypes.byref(n))
    k32.CloseHandle(wintypes.HANDLE(alca))
    return buf.value.rsplit("\\", 1)[-1].lower() if ok else ""


def _abrir_mss():
    import mss
    fabrica = getattr(mss, "MSS", None) or mss.mss
    return fabrica()


def _printwindow(hwnd, larg: int, alt: int):
    """Pede ao Windows o conteúdo da própria janela (funciona mesmo com outra janela por cima).
    Devolve BGR ou None se a janela não aceitar esse tipo de captura."""
    import ctypes
    from ctypes import wintypes
    user32, gdi32 = ctypes.windll.user32, ctypes.windll.gdi32

    class BITMAPINFOHEADER(ctypes.Structure):
        _fields_ = [("biSize", wintypes.DWORD), ("biWidth", wintypes.LONG), ("biHeight", wintypes.LONG),
                    ("biPlanes", wintypes.WORD), ("biBitCount", wintypes.WORD), ("biCompression", wintypes.DWORD),
                    ("biSizeImage", wintypes.DWORD), ("biXPelsPerMeter", wintypes.LONG),
                    ("biYPelsPerMeter", wintypes.LONG), ("biClrUsed", wintypes.DWORD),
                    ("biClrImportant", wintypes.DWORD)]

    user32.GetDC.restype, user32.GetDC.argtypes = wintypes.HDC, [wintypes.HWND]
    user32.ReleaseDC.restype, user32.ReleaseDC.argtypes = ctypes.c_int, [wintypes.HWND, wintypes.HDC]
    user32.PrintWindow.restype, user32.PrintWindow.argtypes = wintypes.BOOL, [wintypes.HWND, wintypes.HDC, wintypes.UINT]
    gdi32.CreateCompatibleDC.restype, gdi32.CreateCompatibleDC.argtypes = wintypes.HDC, [wintypes.HDC]
    gdi32.CreateCompatibleBitmap.restype = wintypes.HBITMAP
    gdi32.CreateCompatibleBitmap.argtypes = [wintypes.HDC, ctypes.c_int, ctypes.c_int]
    gdi32.SelectObject.restype, gdi32.SelectObject.argtypes = wintypes.HGDIOBJ, [wintypes.HDC, wintypes.HGDIOBJ]
    gdi32.GetDIBits.restype = ctypes.c_int
    gdi32.GetDIBits.argtypes = [wintypes.HDC, wintypes.HBITMAP, wintypes.UINT, wintypes.UINT,
                                ctypes.c_void_p, ctypes.c_void_p, wintypes.UINT]
    gdi32.DeleteObject.restype, gdi32.DeleteObject.argtypes = wintypes.BOOL, [wintypes.HGDIOBJ]
    gdi32.DeleteDC.restype, gdi32.DeleteDC.argtypes = wintypes.BOOL, [wintypes.HDC]

    dc = user32.GetDC(hwnd)
    if not dc:
        return None
    mem = bmp = antigo = None
    try:
        mem = gdi32.CreateCompatibleDC(dc)
        bmp = gdi32.CreateCompatibleBitmap(dc, larg, alt)
        if not mem or not bmp:
            return None
        antigo = gdi32.SelectObject(mem, bmp)
        ok = user32.PrintWindow(hwnd, mem, 0x1 | 0x2)      # só a área útil + conteúdo acelerado por GPU
        gdi32.SelectObject(mem, antigo)
        antigo = None
        if not ok:
            return None
        cab = BITMAPINFOHEADER()
        cab.biSize = ctypes.sizeof(BITMAPINFOHEADER)
        cab.biWidth, cab.biHeight = larg, -alt             # negativo = linhas de cima para baixo
        cab.biPlanes, cab.biBitCount, cab.biCompression = 1, 32, 0
        buf = ctypes.create_string_buffer(larg * alt * 4)
        linhas = gdi32.GetDIBits(mem, bmp, 0, alt, buf, ctypes.byref(cab), 0)
        if linhas != alt:
            return None
        img = np.frombuffer(buf, dtype=np.uint8).reshape(alt, larg, 4)[:, :, :3].copy()
        return img if int(img.max()) > 24 else None        # tudo preto = a janela não suporta
    finally:
        if antigo:
            gdi32.SelectObject(mem, antigo)
        if bmp:
            gdi32.DeleteObject(bmp)
        if mem:
            gdi32.DeleteDC(mem)
        user32.ReleaseDC(hwnd, dc)


def _esperar(pedir):
    """O ScreenCaptureKit responde em outra thread, com (valor, erro)."""
    pronto, resposta = threading.Event(), []

    def fim(valor, erro):
        resposta[:] = valor, erro
        pronto.set()

    pedir(fim)
    if not pronto.wait(3.0):
        raise TimeoutError("o ScreenCaptureKit não respondeu em 3 s")
    valor, erro = resposta
    if erro is not None and (str(erro.domain()), erro.code()) == RECUSA_SCK:
        raise PermissionError(f"ScreenCaptureKit: {erro}")
    if erro is not None or valor is None:
        raise OSError(f"ScreenCaptureKit: {erro}")
    return valor


def _bgr(imagem) -> np.ndarray:
    """CGImage para BGR, desenhando num buffer nosso: sem folga no fim das linhas e já em sRGB,
    porque a tela do Mac é P3 e o leitor separa ouro de bronze pela cor."""
    import Quartz
    w, h = Quartz.CGImageGetWidth(imagem), Quartz.CGImageGetHeight(imagem)
    buf = np.zeros((h, w, 4), np.uint8)
    ctx = Quartz.CGBitmapContextCreate(buf, w, h, 8, w * 4, Quartz.CGColorSpaceCreateWithName(Quartz.kCGColorSpaceSRGB),
                                       Quartz.kCGImageAlphaPremultipliedFirst | Quartz.kCGBitmapByteOrder32Little)
    Quartz.CGContextDrawImage(ctx, Quartz.CGRectMake(0, 0, w, h), imagem)
    return buf[:, :, :3].copy()


def _foto_mac(guardado: dict, numero: int, caixa: tuple, direta: bool):
    """A janela sozinha (direta) ou a área dela na tela, sem as janelas deste programa. Em pixels nativos.
    `guardado` leva a lista de janelas do ScreenCaptureKit de uma foto direta para a outra: buscá-la é caro."""
    import objc
    import Quartz
    import ScreenCaptureKit as sck
    with objc.autorelease_pool():                  # roda numa thread a cada 80 ms
        Quartz.CGMainDisplayID()                   # sem isto um processo sem janela morre com CGS_REQUIRE_INIT
        x, y, w, h = caixa
        try:
            # a foto da tela é rara e busca sempre: um menu ou o guia abertos depois também têm que ficar de fora
            # a posição vai na chave: em outro monitor a escala pode ser outra
            conteudo = guardado.get((numero, *caixa)) if direta else None
            if conteudo is None:
                buscar = sck.SCShareableContent.getShareableContentExcludingDesktopWindows_onScreenWindowsOnly_completionHandler_
                conteudo = _esperar(lambda f: buscar(True, True, f))
                guardado.clear()
                guardado[numero, *caixa] = conteudo
            config = sck.SCStreamConfiguration.alloc().init()
            if direta:
                janela = next((j for j in conteudo.windows() if j.windowID() == numero), None)
                if janela is None:
                    raise OSError("a janela não está na lista do ScreenCaptureKit")
                filtro = sck.SCContentFilter.alloc().initWithDesktopIndependentWindow_(janela)
                tamanho = filtro.contentRect().size
                larg, alt = tamanho.width, tamanho.height
            else:
                monitores = list(conteudo.displays())
                monitor = next((m for m in monitores if Quartz.CGRectContainsPoint(m.frame(), (x + w / 2, y + h / 2))),
                               monitores[0])
                # janela por janela: excluir o programa pode levar junto outro processo do mesmo pacote (Python.app)
                minhas = [j for j in conteudo.windows() if (dono := j.owningApplication()) and dono.processID() == os.getpid()]
                filtro = sck.SCContentFilter.alloc().initWithDisplay_excludingWindows_(monitor, minhas)
                origem = monitor.frame().origin
                config.setSourceRect_(Quartz.CGRectMake(x - origem.x, y - origem.y, w, h))
                larg, alt = w, h
            escala = filtro.pointPixelScale()
            config.setWidth_(round(larg * escala))
            config.setHeight_(round(alt * escala))
            config.setShowsCursor_(False)
            config.setIgnoreShadowsSingleWindow_(True)
            config.setColorSpaceName_(Quartz.kCGColorSpaceSRGB)
            img = _bgr(_esperar(lambda f: sck.SCScreenshotManager.captureImageWithFilter_configuration_completionHandler_(
                filtro, config, f)))
        except Exception:
            guardado.clear()                       # a foto falhou: busca as janelas de novo na próxima
            raise
        return None if direta and _preta(img, escala) else img


def _preta(img: np.ndarray, escala: float) -> bool:
    """Preta, como no _printwindow. A foto da janela no Mac traz a barra de título (28 pontos), sempre clara."""
    return int(img[round(28 * escala):].max(initial=0)) <= 24


class CapturaJanela:
    descricao = "janela"

    def __init__(self, titulo):
        # aceita um trecho de título ou uma lista deles (vale a primeira janela que bater com qualquer um)
        lista = titulo if isinstance(titulo, (list, tuple)) else [titulo]
        self.titulos = [str(t).lower() for t in lista if t]
        self.sct = None
        self.erro = self.detalhe = ""
        self.metodo = ""           # "direta" (lê a janela mesmo coberta) ou "tela" (precisa estar visível)
        self.janela = ""
        self._direta_em = 0.0      # quando tentar a captura direta de novo
        self._sck = {}             # macOS: o que _foto_mac guarda de um quadro para o outro
        _preparar_dpi()

    def _achar(self):
        if EH_MAC:
            return self._achar_mac()
        janelas = listar_janelas()
        for trecho in self.titulos:                  # a ordem da lista é a ordem de preferência
            for bate in (str.__eq__, str.__contains__):      # título igual ganha de título parecido
                for h, t in janelas:
                    if bate(t.lower(), trecho):
                        return h, t
        return None

    def _achar_mac(self):
        """Título igual (a maior janela, se houver várias), o programa do celular e só então título parecido."""
        janelas = _de_outros(_info_mac(), os.getpid())
        for trecho in self.titulos:
            iguais = [a for a in janelas if a[1].lower() == trecho]
            if iguais:
                return max(iguais, key=_area)[:2]
        achada = janela_do_celular()
        # com o celular minimizado, uma página sobre ele no navegador não é o celular
        if achada or _celular_aberto():
            return achada
        return next(((n, t) for trecho in self.titulos for n, t, _ in janelas if trecho in t.lower()), None)

    def _medir_mac(self):
        """(foto direta, foto da tela) da janela do celular, ou None com o motivo em `erro`."""
        if not _preflight():          # não tem_permissao(): depois de uma recusa, só tentando de novo se sabe que passou
            self.erro = "sem_permissao"
            return None
        achada = self._achar()
        if not achada:
            if _celular_aberto():
                self.erro = "minimizada"
            else:
                self.erro = "sem_janela"
            return None
        numero, self.janela = achada
        j = next((j for j in _info_mac() if j["kCGWindowNumber"] == numero), None)
        if j is None:                                    # fechou agora há pouco
            self.erro = "sem_janela"
            return None
        caixa = _caixa(j)
        if caixa[2] < 120 or caixa[3] < 200:
            self.erro = "janela_pequena"
            return None
        return (lambda: _foto_mac(self._sck, numero, caixa, True)), (lambda: _foto_mac(self._sck, numero, caixa, False))

    def _medir_windows(self):
        import ctypes
        from ctypes import wintypes
        user32 = ctypes.windll.user32
        achada = self._achar()
        if not achada:
            self.erro = "sem_janela"
            return None
        hwnd, self.janela = achada
        if user32.IsIconic(hwnd):
            self.erro = "minimizada"
            return None
        rc = wintypes.RECT()
        user32.GetClientRect(hwnd, ctypes.byref(rc))
        pt = wintypes.POINT(0, 0)
        user32.ClientToScreen(hwnd, ctypes.byref(pt))
        larg, alt = rc.right - rc.left, rc.bottom - rc.top
        if larg < 120 or alt < 200:
            self.erro = "janela_pequena"
            return None

        def tela():
            if self.sct is None:
                self.sct = _abrir_mss()
            bruto = np.array(self.sct.grab({"left": int(pt.x), "top": int(pt.y), "width": int(larg), "height": int(alt)}))
            return _apagar(np.ascontiguousarray(bruto[:, :, :3]), int(pt.x), int(pt.y), _minhas_janelas())

        return (lambda: _printwindow(hwnd, int(larg), int(alt))), tela

    def capturar(self):
        global _recusada
        if EH_MAC:
            medida = self._medir_mac()
        elif EH_WINDOWS:
            medida = self._medir_windows()
        else:
            self.erro = "so_windows"
            return None
        if not medida:
            return None
        try:
            img = self._fotografar(*medida)
        except PermissionError as e:
            if not EH_MAC:
                raise
            if not _recusada:                    # uma vez só: o laço tenta de novo a cada 0,8 s
                log.warning("captura recusada: %s", e)
            _recusada, self.erro = True, "sem_permissao"
            return None
        _recusada = False
        return img

    def _fotografar(self, direta, tela):
        if time.monotonic() >= self._direta_em:
            try:
                img = direta()
            except Exception as e:
                if EH_MAC and isinstance(e, PermissionError):
                    raise                        # sem permissão a foto da tela também não sai
                img = None
                if EH_MAC:                       # ninguém aqui tem Mac: o motivo precisa chegar ao registro
                    log.warning("foto direta: %s", e)
            if img is not None:
                self.metodo, self.erro = "direta", ""
                return img
            # Ou a janela não aceita, ou a tela do celular ficou toda preta por um instante: fotografa a tela
            # e tenta de novo daqui a pouco. Desistir de vez deixava a janelinha na foto pelo resto da sessão.
            self._direta_em = time.monotonic() + 5.0
        img = tela()
        self.metodo, self.erro = "tela", ""
        return img


class CapturaRegiao:
    descricao = "região"

    def __init__(self, regiao):
        self.regiao = [int(v) for v in regiao]
        self.sct = None
        self.erro = self.detalhe = ""
        _preparar_dpi()

    def capturar(self):
        if self.sct is None:
            self.sct = _abrir_mss()
        x, y, w, h = self.regiao
        bruto = np.array(self.sct.grab({"left": x, "top": y, "width": w, "height": h}))
        return _apagar(np.ascontiguousarray(bruto[:, :, :3]), x, y, _minhas_janelas())


class CapturaAdb:
    descricao = "adb"

    def __init__(self, adb: str = "adb", serial: str = ""):
        self.cmd = [adb] + (["-s", serial] if serial else []) + ["exec-out", "screencap", "-p"]
        self.erro = self.detalhe = ""

    def capturar(self):
        try:
            extra = {"creationflags": 0x08000000} if EH_WINDOWS else {}   # sem abrir janela preta
            r = subprocess.run(self.cmd, capture_output=True, timeout=8, **extra)
        except FileNotFoundError:
            self.erro, self.detalhe = "erro_captura", "adb não encontrado"
            return None
        except subprocess.TimeoutExpired:
            self.erro, self.detalhe = "erro_captura", "o adb demorou demais para responder"
            return None
        if r.returncode != 0 or len(r.stdout) < 1000:
            self.erro, self.detalhe = "erro_captura", "adb sem imagem: " + r.stderr.decode(errors="ignore").strip()[:80]
            return None
        img = cv2.imdecode(np.frombuffer(r.stdout, np.uint8), cv2.IMREAD_COLOR)
        if img is None:
            self.erro, self.detalhe = "erro_captura", "não consegui decodificar a imagem do adb"
            return None
        self.erro = ""
        return img


def criar(cfg: dict):
    modo = (cfg.get("modo") or "janela").lower()
    if modo == "adb":
        return CapturaAdb(cfg.get("adb") or "adb", cfg.get("serial") or "")
    if modo in ("regiao", "região"):
        return CapturaRegiao(cfg.get("regiao") or [0, 0, 450, 950])
    return CapturaJanela(cfg.get("titulo_janela") or "AirMirror")

