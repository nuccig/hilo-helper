---
title: Android panel and screens prototype — technical plan
status: approved
spec: ./spec.md
created: 2026-12-25
---

# Plan — Protótipo do painel e das telas do Android

## Approach

Uma página HTML sem dependências mostra cada estado do painel e cada tela num celular de 412 dp.
O endereço escolhe o que aparece (`#higher`, `#menu`), então o dono abre no navegador e um script captura tudo.
O script usa o Chrome instalado e o WebSocket do Node, sem pacote novo. O mesmo script mede e testa os gestos.

## Components & changes

Tudo em `.orquestrador/android-prototipo/`.

| Component | Change | Notes |
| --- | --- | --- |
| `prototipo/index.html` | criar | moldura, seletor de estado e idioma; sem moldura quando o endereço tem `?nu` |
| `prototipo/base.css` | criar | cores, fontes e peças comuns; fontes por `../../../site/fontes/` |
| `prototipo/rodada.js` | criar | a tela de jogo inventada, com as proporções medidas |
| `prototipo/painel.js` | criar | os estados do painel, textos en e ru, toque e arraste |
| `prototipo/telas.js` | criar | as telas do app, em inglês |
| `prototipo/capturar.mjs` | criar | captura, mede e testa; exit ≠ 0 em falha |
| `prototipo/textos-novos.md` | criar | frases que não existem em `hol/idiomas/en.json` |
| `capturas/*.png` | criar | 1080x2400 |

## Data & contracts

- Registro: cada arquivo de tela faz `window.TELAS[id] = { titulo, idiomas, montar(raiz, idioma) }`. `capturar.mjs` percorre o registro.
- Zona livre do painel: de 740 a 890 dp de altura, numa tela de 914 dp. Os números moram em `rodada.js`.
- Textos: frase que existe em `hol/idiomas/{en,ru}.json` é copiada sem mudança. Frase nova entra em `textos-novos.md`.
- Dicas: escudo, bandeira e posição desenhados em SVG. Nenhuma arte do jogo e nenhum arquivo de `dados/`.

## Trade-offs (aprovados pelo dono em 2026-12-25)

| # | Opções | Escolha |
| --- | --- | --- |
| T1 | Verde do PC `#0b8a4b` (4,42:1 com branco) ou `#0a8045` (5,02:1) | `#0a8045` só no Android: a frase do painel é pequena e o PC fica como está |
| T2 | O menu é a primeira tela do app, com um botão grande de começar, ou uma lista atrás de um botão ≡ | primeira tela: um toque a menos a cada sessão |
| T3 | Fontes do site (Anybody, Atkinson) ou a do Android (Roboto) | fontes do site: a mesma marca, licença OFL e já no repositório |

## Decisions (ADRs)

Nenhum. O protótipo é descartável, e a decisão de layout fica na issue #21.

## Risks

- A fonte Anybody pode não ter cirílico → o script confere; se faltar, o título em russo usa outra fonte, e isso vai para o PR.
- Frase russa longa pode passar de duas linhas → o script mede a altura contra a zona livre.
- O protótipo mostra HTML, não Compose → o PR diz que sombra e fonte podem mudar um pouco na construção.

## Verification approach

| ACs | Prova |
| --- | --- |
| 007, 008, 010, 017, 018 | `node prototipo/capturar.mjs` em 412 e 360 dp, com exit 0 |
| 001 a 006, 009, 011 a 016 | o controller olha cada captura |
| 019 | `git diff --name-only origin/fase/27-android...HEAD` |
| 020 | body do PR com links por SHA |

O gate do repositório roda também, para provar que nada do PC mudou.

## Matriz AC ↔ task

| Task | ACs |
| --- | --- |
| 001-painel | 001 a 010, 017, 018, 019 |
| 002-telas | 011 a 018, 019 |
| controller | 020 |
