---
id: 001
title: Frases novas do Android nos 5 idiomas
covers: [AC-037, AC-040]
depends_on: []
skills: []
scope:
  - hol/idiomas/{en,pt,es,de,ru}.json
  - site/idiomas/{en,pt,es,de,ru}.json
---

# 001 — Frases

Sem Gradle e sem emulador: a task 002 compila ao mesmo tempo. Troque cada arquivo de uma vez, nunca pela metade.

## O que fazer

1. Em `hol/idiomas/`, no fim de cada arquivo, as chaves abaixo. O inglês é este. Traduza para pt (Brasil), es, de e ru com o tom e o tratamento que o arquivo já usa, e com as palavras que ele já escolheu para "painel", "leitura" e "Start reading" (`android.comecar`): quem cita um botão cita o rótulo dele.

| Chave | en |
| --- | --- |
| `android.ver_como` | See how |
| `android.guia.comecar.titulo` | How to start |
| `android.guia.comecar.1` | Tap Start reading. |
| `android.guia.comecar.2` | Android asks to capture your screen. Tap Start. |
| `android.guia.comecar.2.botao` | Start |
| `android.guia.comecar.3` | Open Higher or Lower. |
| `android.guia.comecar.3.texto` | The panel shows up at the bottom, under the game's buttons. |
| `android.guia.mover.titulo` | Move the panel |
| `android.guia.encolher.titulo` | Tap to shrink |
| `android.guia.encolher.texto` | It becomes a dot with the color. Tap the dot to open it. |
| `android.guia.arrastar.titulo` | Drag to move |
| `android.guia.arrastar.texto` | Put it wherever it is out of your way. |
| `android.guia.parar.titulo` | Drag to the X to stop |
| `android.guia.parar.texto` | The X shows up while you drag. |
| `android.guia.treinar` | Try it on the panel below. |
| `android.guia.passo` | Step {n} of 3 |
| `tutorial.jogar.texto.android` | Open Higher or Lower on your phone. The color of the panel tells you what to do: |
| `estat.vazia.android` | Finish a run while the app is reading to see your numbers here. |

   O botão do passo 2 é o do pedido do Android: use a palavra que o Android usa nesse idioma para "Start".
2. Em `site/idiomas/`, antes de `novidades.130.mac`:

| Chave | en |
| --- | --- |
| `novidades.140.android` | Android (experimental): HiLo Helper now runs on the same phone as the game. Nobody has tried it on a real phone yet. If something breaks, tell us in the menu, "Tell me what broke". |
| `novidades.140.painel` | Android: the answer floats over the game. Drag the panel out of your way, or tap it to shrink it to a dot. |
| `novidades.140.numeros` | Android: skips, run summary and stats, as on the PC. Your numbers stay on the phone. |

   O nome citado do item do menu é o de `menu.bug.android` em cada idioma. Siga a tradução de `novidades.130.mac` no que for igual.
3. Não toque em `VERSAO`, `site/index.html` nem `CHANGELOG.md` (D3 da spec).

## Acceptance check

- [ ] `.venv/Scripts/python -m hol.testes --completo` sai com 0: mesmas chaves e mesmos campos nos 5 idiomas.
- [ ] Um script mostra, por idioma, que toda frase que cita um botão contém o rótulo dele (`android.comecar`, `android.guia.comecar.2.botao`, `menu.bug.android`). Se a gramática do idioma impede, diga no Report.

## Context

- Leia as frases `android.*` que já existem antes de escrever. O Report traz a tabela com as 5 versões.
