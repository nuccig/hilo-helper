---
title: Android spike - capture and overlay on the emulator
status: approved
created: 2026-12-24
---

# Spec — Verificação: o jogo pode ser capturado e coberto por um painel no emulador?

## Problem

O app Android vai rodar no mesmo celular do jogo. Se o jogo bloqueia a captura de tela, ou se o
toque não chega ao jogo com um painel por cima, o app não serve. A resposta vem antes do app.

## Users & job to be done

O dono do projeto decide se o Android (#27) segue, com quatro respostas medidas.

## Scope

**In:**
- Um APK descartável: MediaProjection em foreground service e um painel vazio flutuante.
- Um AVD novo, `hilo`, com Play Store.
- Um comentário na issue #19 com as quatro respostas, a versão do Android e a imagem usada.

**Out:**
- Merge de qualquer código. OCR no celular. Layout do painel. Teste em celular real.
- Uso ou alteração do AVD `cuidado35`.
- Print do jogo no repositório, no PR ou na issue.

## Acceptance criteria

- [ ] **AC-001** — **WHEN** o dono instala o jogo pela Play Store e o abre **THEN** o registro diz se ele instala e abre.
- [ ] **AC-002** — **WHILE** o jogo está na frente **WHEN** o APK captura pela MediaProjection dele **THEN** a estatística de pixels diz se o quadro é preto ou tem conteúdo.
- [ ] **AC-003** — **WHILE** o painel está sobre o jogo **WHEN** há um toque fora dele **THEN** o registro diz se o painel continua visível e se o jogo reage.
- [ ] **AC-004** — **WHEN** um quadro capturado passa por `python -m hol --imagem` **THEN** o registro diz se a rodada foi lida.
- [ ] **AC-005** — **GIVEN** um app comum na frente, sem o jogo **WHEN** o APK captura e há um toque fora do painel **THEN** o quadro não é preto e o app recebe o toque. Este controle passa antes do jogo.
- [ ] **AC-006** — **AFTER** a verificação **THEN** as respostas estão na issue #19 e nada foi mergeado.

## Constraints

- Quadros ficam fora do worktree. O agente os julga por números e pela saída em texto do leitor, sem abrir a imagem.
- A senha do Google nunca passa pelo chat. O APK não captura durante o login.

## Prior decisions (issue #19)

- Jogo não instala ou não abre: o Android segue, validado só pela demo.
- Captura preta ou toque que não passa: parar e avisar o dono.
