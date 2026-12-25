---
title: macOS (experimental) — technical plan
status: approved
spec: ./spec.md
created: 2026-12-24
---

# Plan — rodar o app num Mac

## Approach

O macOS entra nos pontos que já separam plataforma: `captura.py`, `pastas.py`, `textos.py`, `rede.sistema`
e `Painel.fonte`. O fluxo de `CapturaJanela` (direta, depois foto da tela sem as janelas do app) vale para os
dois sistemas. Os textos de Mac são uma camada: `t(chave)` usa `<chave>.mac` no Mac quando ela existe. Assim
nenhuma chamada muda.

## Components & changes

| Component | Change | Notes |
| --- | --- | --- |
| `requirements.txt` | modify | `pyobjc-framework-Quartz==13.1` e `pyobjc-framework-ScreenCaptureKit==13.1`, com `; sys_platform == "darwin"`. Trazem AppKit e Foundation. Wheels cp314 universal2 conferidas no PyPI |
| `hol/captura.py` | modify | lista, programa, permissão, medida e foto da janela no macOS |
| `.github/workflows/build.yml` | modify | job `macos`: testes, lista de janelas, abertura do app, foto da tela |
| `hol/textos.py`, `hol/idiomas/*.json` | modify | camada `.mac`, idioma do sistema, textos novos |
| `hol/pastas.py`, `hol/rede.py` | modify | pasta do usuário; `macOS 15.7 (arm64)` no relato |
| `hol/painel.py`, `hol/tutorial.py` | modify | fonte, selo, movimento reduzido, guia e permissão |
| `hol/testes.py` | modify | testes com dados falsos nos dois sistemas; captura real só no macOS |

## Contrato entre as tasks (`hol/captura.py`)

- `EH_MAC: bool`
- `programa(id) -> str`: no macOS, o identificador do programa em minúsculas; sem ele, o nome do executável.
- `CELULAR_MAC = {"iphone": "com.apple.screencontinuity", "android": "scrcpy"}`
- `janela_do_celular(qual: str = "") -> tuple | None`: `(id, titulo)`; vazio procura os dois. Só no macOS.
- `tem_permissao() -> bool`: `True` fora do macOS. Nunca abre pergunta do sistema.
- `pedir_permissao()`: mostra a pergunta do sistema e abre o ajuste.
- Código de estado novo: `sem_permissao`.

## Trade-offs

- **T1 — PyObjC, e não ctypes.** PyObjC é uma dependência a mais, só no Mac. Ler dicionários do Quartz com ctypes
  pede dezenas de linhas de CoreFoundation que ninguém aqui consegue depurar.
- **T2 — ScreenCaptureKit, por escolha do dono no gate.** A alternativa era `CGWindowListCreateImage`, síncrona e curta,
  mas obsoleta desde o macOS 15. ScreenCaptureKit é assíncrona: a captura espera o callback com prazo. A lista de
  janelas continua no Quartz (`CGWindowListCopyWindowInfo` não é obsoleta e funciona sem permissão).
- **T3 — a foto sai em sRGB.** A tela do Mac é P3, e o leitor separa ouro de bronze pela cor.
- **T4 — o plano B também é ScreenCaptureKit**: a tela sem as janelas do próprio app, excluídas uma a uma, recortada na área da janela, em pixels
  nativos. O modo `regiao`, que só se liga no `config.json`, continua com `mss` e `_apagar`.

Não há `docs/adr/` neste repo. As decisões ficam aqui e no corpo do PR.

## Tasks

| Task | ACs | Depende de |
| --- | --- | --- |
| 001 captura e job de CI | 001, 002, 003, 004, 005, 006, 013 | — |
| 002 textos, guia, painel, pastas | 007, 008, 009, 010, 011, 012, 014 | 001 |

Em série: `testes.py` é das duas. O log do runner da 001 é lido antes da 002.

## Risks

- O runner pode não ter a permissão de gravação. Nesse caso AC-005 fica "não confirmado" no PR.
- Um job de macOS instável deixa PRs vermelhos. O job não segura o release.

## Verification approach

`verify_gate` no Windows. Log e foto do job de macOS. Capturas do painel e do guia nos 5 idiomas, com o modo Mac
ligado à força no Windows, mais a foto real do runner.
