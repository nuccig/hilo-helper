---
id: 002
title: Telas do app
status: pending
depends_on: [001]
covers: [AC-011, AC-012, AC-013, AC-014, AC-015, AC-016, AC-017, AC-018, AC-019]
ears_pattern: WHERE/WHEN/THEN
created: 2026-12-25
---

# Task 002 — Telas do app

## Goal

O dono vê as telas do app em tamanho de celular, com a mesma identidade do painel.

## File scope (disjoint)

Em `.orquestrador/android-prototipo/`. Esta task roda depois da 001 e pode tocar os arquivos dela:

- `prototipo/telas.js`, `prototipo/index.html`, `prototipo/base.css`, `prototipo/capturar.mjs`, `prototipo/textos-novos.md`
- `capturas/tela-*.png`

## Governing skill

`frontend-design:frontend-design`, dentro da identidade da task 001.

## Telas (só em inglês)

| id | Conteúdo |
| --- | --- |
| `first-run` | O que o app faz em uma frase. Três permissões, cada uma com motivo e botão: "Display over other apps" (feita), notificação (próxima), captura de tela (o Android pergunta a cada sessão). Download das cartas em andamento. |
| `menu` | A primeira tela do app (T2). Nome, selo "experimental", botão grande "Start reading". Depois a lista: Your stats, Setup guide, Demo, What's new, Language, Update cards, Check for app updates, Tell me what broke (fixo e em destaque), Buy me a coffee, versão. |
| `guide-start` | Passo 1: como começar (Start reading, aceitar a captura da tela inteira, abrir o jogo). Ilustrado. |
| `guide-colors` | Passo 2: o que cada cor manda fazer. Reuse `tutorial.jogar.*`. |
| `guide-panel` | Passo 3: toque encolhe, arrastar move, arrastar até o X para. Ilustrado com o painel real. |
| `stats` | Os nove números de `hol/estatisticas.py`, as duas frases e a tabela de runs recentes. |
| `demo` | A rodada inventada, o painel `higher` no lugar dele, e a explicação `demo.ACIMA.*` com Back, Next e Close demo. A explicação não cobre os botões do jogo nem o painel. |
| `whats-new` | "What's new in 1.4.0", lista de mudanças inventada e curta sobre o Android, "All changes" e "Close". |

## Steps

1. Leia `prototipo/` inteiro, `hol/tutorial.py`, `hol/estatisticas.py`, `hol/novidades.py`, `hol/demo.py` e `hol/idiomas/en.json`.
2. Registre as telas em `window.TELAS`. Reuse as peças da 001: não copie o painel nem a rodada.
3. Reuse os textos de `en.json` quando servirem ao celular. Troque os que falam de PC, janela ou clique. Registre as frases novas.
4. Rode `capturar.mjs`. Olhe cada PNG com `Read` e corrija.

## Acceptance check

- [ ] `node prototipo/capturar.mjs` sai 0, com as capturas do painel e das oito telas em 1080x2400.
- [ ] Nenhum texto é cortado a 412 e a 360 dp. Contraste mínimo de 4,5:1. Alvo de toque mínimo de 48 dp nas telas do app.
- [ ] Os totais das estatísticas batem com a tabela e entre si (média, pontos por run).
- [ ] Nenhum texto fala de PC, janela, mouse ou espelhamento.
- [ ] Os botões do guia e da demo navegam na página.

## Context

- Tela longa pode rolar. A captura mostra o topo em 1080x2400, e nada importante fica cortado no meio de uma linha na borda.
- Estilo de app Android: barra de título com voltar, áreas de toque de 48 dp, barra de status e barra de gestos desenhadas.
- O app nunca toca no jogo e não grava a tela. A primeira tela diz isso em uma frase.
- Android 14 ou mais novo pergunta "um app ou tela inteira" na captura; o guia manda escolher a tela inteira.
- Marcação de protótipo: nada de selo ou aviso fora do desenho. O PR explica que é protótipo.
- Proibições: as mesmas da task 001.
