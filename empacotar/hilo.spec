# pyinstaller empacotar/hilo.spec   ->   dist/HiLo Helper/   (no macOS, também dist/HiLo Helper.app)
import sys
from pathlib import Path

from PyInstaller.utils.hooks import collect_data_files, collect_submodules

RAIZ = Path(SPECPATH).parent
sys.path.insert(0, str(RAIZ))
from hol import VERSAO
datas = [(str(RAIZ / "projeto.json"), "."), (str(RAIZ / "LICENSE"), "."), (str(RAIZ / "hol" / "idiomas"), "hol/idiomas"),
         (str(RAIZ / "hol" / "referencias"), "hol/referencias"),
         (str(RAIZ / "site" / "idiomas"), "site/idiomas")]                   # as novidades que o app mostra são as frases do site
datas += collect_data_files("rapidocr")
if (RAIZ / "cartas" / "cards.json").exists():        # pacote de cartas junto: a primeira abertura não depende da internet
    datas.append((str(RAIZ / "cartas"), "cartas"))

a = Analysis([str(RAIZ / "hol" / "__main__.py")], pathex=[str(RAIZ)], datas=datas,
             hiddenimports=collect_submodules("rapidocr", filter=lambda m: ".pytorch" not in m and ".paddle" not in m))
a.binaries = [b for b in a.binaries if "videoio_ffmpeg" not in b[0]]       # 40 MB de vídeo que o app não usa
exe = EXE(PYZ(a.pure), a.scripts, exclude_binaries=True, name="HiLo Helper", console=False, upx=False,
          icon=str(RAIZ / "empacotar" / "hilo.ico"))
pasta = COLLECT(exe, a.binaries, a.datas, name="HiLo Helper", upx=False)
if sys.platform == "darwin":
    # Sem codesign_identity: com ele o PyInstaller liga o hardened runtime, e com certificado próprio as bibliotecas não
    # carregam. Quem assina é o assinar_mac.sh, depois.
    # O identificador é definitivo: mudar faz todos os usuários de Mac perderem a permissão de gravação de tela.
    BUNDLE(pasta, name="HiLo Helper.app", icon=str(RAIZ / "empacotar" / "hilo.ico"),
           bundle_identifier="io.github.nuccig.hilo-helper", version=VERSAO,
           info_plist={"LSMinimumSystemVersion": "15.0", "CFBundleVersion": VERSAO})
