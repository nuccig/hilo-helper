---
title: Android — instalador só com o menu na frente, e download que não para
status: draft
created: 2026-12-28
issue: 49
---

# Spec — instalador e download da atualização no Android

## Problema

A pessoa toca em "Update to version X" e vai jogar. Se a leitura está ligada, o instalador do Android abre por cima do jogo quando o download termina. Se a leitura está desligada, o Android corta a rede do app e o download de 75 MB se perde.

## Users & job to be done

Quem joga no Android (experimental): pedir a atualização, sair do app, e encontrar a versão pronta ao voltar, sem nada por cima do jogo.

## Condição medida

Emulador `hilo`, Android 15, 2026-12-28. App de `4e4d9bd` compilado como 1.3.9, servidor HTTPS local, download de 25 s.

| Caso | O que acontece hoje |
| --- | --- |
| Leitura desligada, HOME durante o download | conexão cortada 4 a 5 s depois. O processo continua vivo e não congelado: só a rede sai. A linha diz "Update failed" |
| Leitura ligada, HOME durante o download | o download termina e o instalador abre por cima da tela inicial |
| Pedido de captura na frente do menu | o instalador abre por cima do pedido. O Android ainda conta o menu como visível |

O corte vale para todo app no Android 15 ([regra](https://developer.android.com/about/versions/15/behavior-changes-all)). A documentação indica um serviço em primeiro plano para o trabalho que a pessoa vê.

## Escopo

**Dentro:**
- Quando o instalador abre.
- O download com o app fora da tela.
- A notificação do download e a frase nova, nos 5 idiomas.

**Fora:**
- Continuar do ponto em que parou depois de uma queda da internet. Uma nova tentativa ainda começa do zero.
- Achados 4 e 10 do #48 (oferta guardada; versões acumuladas no cache).
- Download sem toque da pessoa, aviso de versão nova por notificação, aviso de "pronto para instalar".
- Leitura, painel, versão, tag, release, site e `hol/` (menos `hol/idiomas/`).

## Critérios de aceite

- [ ] **AC-001** — **WHERE** o menu não está na frente **WHEN** o download termina **THEN** o instalador não abre. Vale para a tela inicial, o jogo, outra tela do app e o pedido de captura.
- [ ] **AC-002** — **GIVEN** um download que terminou com o menu fora da frente **WHEN** a pessoa volta ao menu **THEN** o instalador abre sozinho, uma vez. Se ela cancela, ele não volta sozinho, e a linha continua a oferecer a versão.
- [ ] **AC-003** — **WHERE** o menu está na frente **WHEN** o download termina **THEN** o instalador abre, como hoje.
- [ ] **AC-004** — **WHILE** o download corre com o app fora da tela e a leitura desligada **THEN** ele continua até o fim, com um só pedido ao servidor.
- [ ] **AC-005** — **WHILE** o download corre **THEN** há uma notificação que diz qual versão está sendo baixada. Tocar nela abre o app.
- [ ] **AC-006** — **WHEN** o download termina ou falha **THEN** a notificação sai.
- [ ] **AC-007** — **WHERE** o Android nega o serviço em primeiro plano **WHEN** a pessoa pede a atualização **THEN** o app não cai, e o download segue enquanto o app está na tela.
- [ ] **AC-008** — **WHEN** o arquivo não confere ou o download é cortado **THEN** nada muda em relação ao #48: sem instalador, sem arquivo, e a linha deixa tentar de novo.
- [ ] **AC-009** — **AFTER** a run **THEN** a frase nova existe nos 5 idiomas, e o PR tem captura da notificação.

## Decisões

- **D1** — Como não perder o download: _em aberto_. Recomendação: serviço em primeiro plano, com notificação. Isto muda o "fora de escopo" da spec do #24 ("download em segundo plano").
- **D2** — O download terminou fora do menu: _em aberto_. Recomendação: o instalador abre sozinho na volta ao menu.
- **D3** — "App na tela" é o menu em primeiro plano, e não qualquer tela do app. As estatísticas abrem do painel, por cima do jogo, e o pedido de captura não pode ser coberto.

## Decisões anteriores (não reabrir)

- #24: a pessoa sempre confirma no instalador. O sha256 é conferido antes. Só a linha do menu avisa de versão nova.

## Verificação

| AC | Prova |
| --- | --- |
| 001, 002, 003 | `ProgramaTest`, e roteiro no emulador nos três casos medidos acima |
| 004, 005, 006 | roteiro no emulador: vermelho na base (acima), verde no fim; log do servidor |
| 007 | roteiro no emulador com o serviço negado |
| 008 | `ProgramaTest`, casos que já existem |
| 009 | gate e captura |

O gate do PC só prova as frases. Um teste com servidor de mentira não prova o AC-004: o Android não corta a rede de um processo de teste.
