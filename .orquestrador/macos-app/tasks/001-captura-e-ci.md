---
id: 001
title: Capture a window on macOS and prove it in CI
status: pending
depends_on: []
covers: [AC-001, AC-002, AC-003, AC-004, AC-005, AC-006, AC-013]
created: 2026-12-24
---

# Task 001 — captura no macOS e job de CI

## File scope (disjoint)

- `requirements.txt`
- `hol/captura.py`
- `hol/testes.py`
- `hol/idiomas/*.json` (só `estado.sem_permissao.titulo` e `.ajuda`)
- `.github/workflows/build.yml`

## Governing skill

none.

## Steps

1. `requirements.txt`: `pyobjc-framework-Quartz==13.1` e `pyobjc-framework-ScreenCaptureKit==13.1`, as duas com `; sys_platform == "darwin"`.
2. `captura.py`: siga o contrato em `plan.md` § Contrato. Importe `Quartz`, `AppKit` e `ScreenCaptureKit` só dentro das funções de macOS.
   - Uma função pura recebe a lista de `CGWindowListCopyWindowInfo` (dicionários; as constantes `kCGWindow*` valem o
     próprio nome, por exemplo `"kCGWindowLayer"`) e devolve as janelas de outros programas: camada de 0 a 19,
     alfa > 0, pid diferente. O título é `kCGWindowName` ou, vazio, `kCGWindowOwnerName`. Ela roda no Windows.
   - `_minhas_janelas` no macOS: as do próprio pid, em qualquer camada, em pontos.
   - `programa` no macOS: `NSRunningApplication.runningApplicationWithProcessIdentifier_`; `bundleIdentifier`, senão
     o nome do executável, senão `kCGWindowOwnerName`. Tudo em minúsculas.
   - `janela_do_celular`: entre as janelas do programa, a de maior área (o programa pode ter janelas auxiliares).
   - `CapturaJanela._achar` no macOS: título primeiro, como hoje; depois `janela_do_celular()`.
   - Nenhuma janela na tela, mas uma do celular fora dela (minimizada ou em outra Mesa): erro `minimizada`.
   - Sem permissão: erro `sem_permissao`, antes de procurar a janela. `CGPreflightScreenCaptureAccess` não pergunta nada.
   - `pedir_permissao`: `CGRequestScreenCaptureAccess` e depois
     `x-apple.systempreferences:com.apple.preference.security?Privacy_ScreenCapture` com `open`.
   - Foto da janela com ScreenCaptureKit (não use `CGWindowListCreateImage`):
     - `SCShareableContent.getShareableContentExcludingDesktopWindows_onScreenWindowsOnly_completionHandler_(True, True, f)`
       dá os `SCWindow` (`windowID()`), `SCDisplay` e `SCRunningApplication` (`processID()`). Guarde o resultado e busque de
       novo só quando a janela mudar de id ou de tamanho, ou quando a foto falhar: a busca é cara para 80 ms.
     - `SCContentFilter.alloc().initWithDesktopIndependentWindow_(w)`. `SCStreamConfiguration`: largura e altura =
       `filtro.contentRect().size` vezes `filtro.pointPixelScale()`; `setShowsCursor_(False)`;
       `setIgnoreShadowsSingleWindow_(True)`; `setColorSpaceName_(Quartz.kCGColorSpaceSRGB)`.
     - `SCScreenshotManager.captureImageWithFilter_configuration_completionHandler_`: o callback recebe `(CGImage, NSError)`.
     - Os callbacks vêm de outra thread. Espere com `threading.Event` e prazo de 3 s; estouro de prazo é falha.
     - Chame `Quartz.CGMainDisplayID()` antes do primeiro uso: sem isso um processo sem janela morre com
       `CGS_REQUIRE_INIT`.
     - `CGImage` para BGR: desenhe num `CGBitmapContextCreate` sRGB, 8 bits,
       `kCGImageAlphaPremultipliedFirst | kCGBitmapByteOrder32Little`, sobre um buffer próprio. Não há folga por linha.
     - Envolva tudo em `objc.autorelease_pool()`: isto roda numa thread a cada 80 ms.
     - Quadro preto devolve `None`, com o mesmo limite do `_printwindow`.
   - Plano B no Mac: `initWithDisplay_excludingApplications_exceptingWindows_`, sem o próprio app, com `setSourceRect_` na
     área da janela (coordenadas relativas ao monitor dela) e a mesma escala. No Windows segue `mss` + `_apagar`.
     O fluxo direta → tela → nova tentativa em 5 s é um só. O código do Windows não muda de comportamento.
   - Linux continua com `so_windows`.
3. `estado.sem_permissao` nos 5 idiomas. Inglês: "Can't see the screen" / "Open Menu, Setup guide, to allow screen
   recording." Use os nomes de menu que cada idioma já usa em `estado.sem_janela.ajuda`.
4. `testes.py`, em `testar_captura`:
   - Dados falsos nos dois sistemas: filtro de janelas, nome do dono sem título, escolha pelo programa com título
     traduzido ("Видеоповтор iPhone"), maior área, janela escolhida à mão ganhando, minimizada, sem permissão.
   - O teste do Windows de hoje continua igual.
   - Só no macOS: se `/System/Applications/iPhone Mirroring.app` existir, confira o `CFBundleIdentifier` com
     `CELULAR_MAC`. Imprima quando não existir.
   - Só no macOS e com permissão: outro processo abre uma janela Tk com título e cores conhecidas, uma janela do
     próprio teste fica por cima, e `CapturaJanela` devolve as cores do outro processo, pelos dois caminhos (`direta` e `tela`). Sem permissão, imprima
     `captura real: SEM permissão neste Mac`. Nunca pule em silêncio.
   - `testar_leitura`: a rodada da demo com uma barra de título clara de 28 px por cima (a foto da janela no Mac traz a
     barra) sai igual.
5. `build.yml`, job `macos` em `macos-15`, `timeout-minutes: 30`, sem `continue-on-error`. `draft-release` continua só com
   `needs: windows`; um comentário diz por quê. Passos: checkout, Python 3.14 com cache, `pip install -r requirements.txt`,
   pacote de cartas (o mesmo código do job do Windows; sem o pacote, falhe), `python -m hol.testes --completo`,
   listar janelas, abrir o app.
   - Listar: abra uma janela do Finder com `open .`, rode `python -m hol.app --listar-janelas` e falhe se a saída for vazia.
   - Abrir: `python -m hol &`. Espere `pronto em` em `registros/ajudante.log` por até 90 s. Falhe se o processo morrer
     ou se o log tiver `ERROR` ou `CRITICAL`. `screencapture -x`. Suba a foto como artefato `macos-screen`, com `if: always()`.

## Acceptance check

- [ ] `.venv/Scripts/python -m hol.testes --completo` sai com 0 no Windows.
- [ ] Cada caso falso do passo 4 falha quando a regra dele é removida.
- [ ] O job `macos` passa no PR (o controller confere).

## Context

Leia `plan.md` § Contrato e § Trade-offs. O repo é em português, com linhas de até cerca de 130 colunas e comentários
que dizem o porquê. `testar_textos` lê o código com regex: todo `erro = "x"` precisa de `estado.x.titulo` e `.ajuda`.
O pacote de cartas no job: veja "Get cards package" no job `windows`. Não crie classe nova de captura.
