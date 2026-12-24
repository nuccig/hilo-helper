---
id: 002
title: Mac guide, badge, menu item, fonts and paths
status: pending
depends_on: [001]
covers: [AC-007, AC-008, AC-009, AC-010, AC-011, AC-012, AC-014]
created: 2026-12-24
---

# Task 002 — textos, guia, painel e pastas

## File scope (disjoint)

- `hol/textos.py`, `hol/idiomas/*.json`
- `hol/pastas.py`, `hol/rede.py`
- `hol/painel.py`, `hol/tutorial.py`
- `hol/testes.py`

## Governing skill

none.

## Steps

1. `textos.t`: no Mac, `<chave>.mac` ganha de `<chave>` quando existe. `detectar`: no Mac,
   `Foundation.NSLocale.preferredLanguages()[0]`. Um app aberto pelo Finder não tem `LANG`.
2. `pastas.py`: função pura com plataforma, ambiente e pasta do usuário. Empacotado no Mac:
   `~/Library/Application Support/HiLo Helper`. O resto não muda.
3. `rede.sistema`: no Mac, `macOS <mac_ver> (<machine>)`.
4. `Painel.fonte`, único lugar: no Mac, a família é `.AppleSystemUIFont`; "Segoe UI Semibold" e "Segoe UI Black" viram negrito.
5. `_animacoes_ligadas`: no Mac, `NSWorkspace.sharedWorkspace().accessibilityDisplayShouldReduceMotion()`.
6. Selo no canto superior direito do painel, só no Mac: pílula `TINTA` com texto branco, chave `selo.experimental`, acima da
   porcentagem (o título começa em y=24). Redesenhe em `_textos_fixos`, por causa da troca de idioma. Ele fica por cima de tudo.
7. Menu: `menu.bug.mac` = "Tell me what broke". Nenhum código novo no menu.
8. Guia no Mac:
   - `LINKS`: iPhone `https://support.apple.com/120421`; Android `https://github.com/Genymobile/scrcpy/blob/master/doc/macos.md`.
   - `_alvo`: a janela escolhida à mão; senão `captura.janela_do_celular(self.celular)`.
   - `_olhar`: sem permissão, estado `sem_permissao`. Na faixa, o texto da direita vira `tutorial.abrir_ajustes` e chama
     `captura.pedir_permissao`. Nos outros estados ele continua "Choose another window".
9. Textos, nos 5 idiomas, no tom dos que já existem. Inglês:

| Chave | Texto |
| --- | --- |
| `selo.experimental` | Experimental |
| `menu.bug.mac` | Tell me what broke |
| `tutorial.celular.texto.mac` | HiLo Helper watches your phone's screen on this Mac and tells you if the next card is likely higher or lower. |
| `tutorial.celular.iphone.como.mac` | Wireless, with iPhone Mirroring |
| `tutorial.iphone.titulo.mac` | Show your iPhone on this Mac |
| `tutorial.iphone.1.mac` | Open iPhone Mirroring on this Mac |
| `tutorial.iphone.1.dica.mac` | It comes with macOS. Not available in the European Union. |
| `tutorial.iphone.2.mac` | Follow the steps to connect your iPhone |
| `tutorial.iphone.2.dica.mac` | Use the same Apple Account on both, with Wi-Fi and Bluetooth on. |
| `tutorial.iphone.3.mac` | Keep the iPhone locked and near the Mac |
| `tutorial.iphone.3.dica.mac` | Play in the window on the Mac. Use the View menu to make it larger. |
| `tutorial.iphone.link.mac` | See Apple's instructions |
| `tutorial.android.titulo.mac` | Show your Android on this Mac |
| `tutorial.android.1.mac` | Install scrcpy |
| `tutorial.android.1.dica.mac` | It's a free program that shows the phone on the Mac. |
| `tutorial.android.3.mac` | Connect the cable and run scrcpy in Terminal |
| `tutorial.estado.sem_janela.iphone.mac` | Waiting for iPhone Mirroring to open… |
| `tutorial.estado.janela_pequena.mac` | The window is too small. Enlarge it. |
| `tutorial.estado.apertado.mac` | Found it, but it's small. Enlarge the window. |
| `tutorial.estado.sem_permissao` | Allow screen recording for HiLo Helper, then reopen it. |
| `tutorial.abrir_ajustes` | Open settings |

   Nome do programa em cada idioma (site da Apple): pt "Espelhamento do iPhone", es "Duplicación del iPhone",
   de "iPhone-Synchronisierung", ru "Видеоповтор iPhone".
10. `testes.py`:
    - Com o Mac ligado à força, nenhum texto de `tutorial.`, `estado.`, `menu.` ou `recado.` resolvido por `t` cita
      `AirMirror`, `Windows`, `.exe` ou `PC` como palavra, nos 5 idiomas. Exceção: `estado.so_windows`.
    - Toda chave `.mac` tem a chave base. As chaves dinâmicas do guia existem nos dois sistemas.
    - `pastas` nas duas plataformas; `sistema()` com o Mac ligado à força; `atualiza_sozinho` é falso no Mac.

## Acceptance check

- [ ] `.venv/Scripts/python -m hol.testes --completo` sai com 0 no Windows.
- [ ] Com o Mac desligado, `t` devolve os mesmos textos de antes, chave a chave.
- [ ] As frases de cada passo cabem na janela do guia nos 5 idiomas (o controller confere nas capturas).

## Context

Leia `plan.md` § Contrato. `testar_textos` exige as mesmas chaves e os mesmos campos nos 5 idiomas. A faixa do guia tem
uma linha: texto à esquerda e link à direita, em 596 px. Frase longa invade o link. O Windows não muda.
