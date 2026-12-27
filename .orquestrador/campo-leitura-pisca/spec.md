---
title: App — a resposta sai mesmo com a leitura mais fraca de um campo repetido piscando
status: approved
created: 2026-12-27
issue: 45
---

# Spec — leitura mais fraca que pisca

## Problema

Um campo de dica é lido duas vezes na mesma rodada e a leitura mais fraca some e volta, ou muda de valor. O app fica em
"lendo as dicas" e não responde. Em outro caso, a resposta some e volta igual.

## Users & job to be done

Quem joga com o app aberto: receber a resposta, e vê-la parada, quando a leitura que vale não mudou.

## Condição medida

Medida neste checkout em 2026-12-27, com leituras montadas à mão, uma a cada 0,3 s. "Antes" é o código anterior ao #43.
A = leitura mais confiável do campo. X, Y = leituras mais fracas do mesmo campo. Há também uma dica de posição.

| Caso | Antes do #43 | Hoje | Com esta spec |
| --- | --- | --- | --- |
| Achado 8: X some e volta | responde só com a tela parada | nunca responde | responde em 1,2 s e fica |
| Achado 8: X muda de valor a cada leitura | responde só com a tela parada | nunca responde | responde em 1,2 s e fica |
| Achado 11: 18/215 e 215/18 trocam de lugar | fica | some e volta igual | fica |
| Achado 10: X nova, uma vez, depois da resposta | some por uma leitura, ou não some com a tela parada | some por 1,2 s e volta igual | fica |
| A leitura mais **forte** some e volta | responde só com a tela parada | nunca responde | nunca responde (D2) |

## Scope

**In:**
- `Firme`, em `hol/app.py`.
- Casos novos em `testar_firme`, em `hol/testes.py`.

**Out:**
- `android/`: issue #47. O PR leva a regra final em lista curta.
- `por_campo`, `Ajudante.analisar`, motor, painel, textos e idiomas.
- Achados 2, 7 e 9 do #43.
- `VERSAO`, `CHANGELOG.md`, tag e release.

## Acceptance criteria

- [x] **AC-001** — **WHILE** a leitura mais fraca de um campo repetido some e volta, e a leitura usada de cada campo é a
      mesma **THEN** a resposta sai no prazo de insistir (1,2 s) e fica.
- [x] **AC-002** — **WHILE** a leitura mais fraca muda de valor a cada leitura, e a leitura usada de cada campo é a mesma
      **THEN** a resposta sai no prazo de insistir e fica.
- [x] **AC-003** — **GIVEN** uma resposta aceita com duas leituras de um campo com a mesma dúvida em ordem inversa
      **WHEN** a mais confiável passa a ser a outra **THEN** a resposta fica, também se outra dica sai da tela.
- [x] **AC-004** — **GIVEN** uma resposta aceita **WHEN** aparece uma leitura nova, mais fraca, de um campo já lido, e a
      leitura usada de cada campo é a mesma **THEN** a resposta fica (D1).
- [x] **AC-005** — **WHILE** a leitura mais forte de um campo some e volta a cada leitura **THEN** nenhuma resposta sai da
      leitura mais fraca (D2).
- [x] **AC-006** — **WHERE** nenhum campo se repete **THEN** `Firme` dá o mesmo resultado de hoje.
- [x] **AC-007** — **WHEN** o gate roda **THEN** os casos que o #43 e o #39 deixaram em `hol/testes.py` passam sem mudança.
- [x] **AC-008** — **WHEN** o gate roda **THEN** ele prova AC-001 a AC-005. Os casos de AC-001 a AC-004 falham sem a
      correção.

"Leitura usada" é a mais confiável do campo (`por_campo`). "A mesma" quer dizer o mesmo valor com as mesmas alternativas,
em qualquer ordem.

## Decisões

- **D1** — Leitura nova e mais fraca não apaga a resposta (achado 10).
  Limite: se depois outra dica sai da tela, a resposta some e volta sem ela (achado 1, aberto no PR).
- **D2** — Leitura mais forte que pisca: o app continua sem responder.

## Decisões anteriores (não reabrir)

- #43: vale a leitura mais confiável; a resposta reabre quando a leitura usada perde e continua na tela.
- #39 e #43: campo repetido conta como uma das três dicas. Por isso o prazo é 1,2 s, também com a tela parada.
- Risco já aceito no #43: com duas confianças quase iguais a resposta pode oscilar.

## Verificação

| AC | Prova |
| --- | --- |
| 001 a 005 | casos em `testar_firme`; 001 a 004 vermelhos sem a correção |
| 006 | sequências aleatórias sem campo repetido, `Firme` de `origin/main` contra a nova |
| 007, 008 | gate; `git diff` de `hol/testes.py` só com linhas novas |

Ninguém viu estes casos numa tela real do jogo. Esta run também não confirma isso.
