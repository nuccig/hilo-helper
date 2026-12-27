---
id: 002
title: A resposta lembra as leituras mais fracas vistas enquanto ela vale
status: reverted by 003
depends_on: [001]
covers: [AC-004, AC-007]
created: 2026-12-27
---

# Task 002 — fix do achado 1

## File scope

- `hol/app.py`, só a classe `Firme`
- `hol/testes.py`, só `testar_firme`, só linhas novas

## Governing skill

none.

## Contexto

`reviews/findings.md`, achado 1. Uma leitura mais fraca chega e a resposta fica (AC-004). Quando outra dica sai da tela, as
usadas mudam, e a leitura fraca, que não está na resposta, parece nova. A resposta some. A `main` não faz isso.

A task 001 proibia guardar leituras toleradas. Esta task troca essa proibição: a medição nova mostrou a regressão.

Regra: `Firme` guarda, com a resposta, o conjunto de leituras vistas (`vistas`).

1. Ao aceitar a resposta, `vistas` = as leituras desse quadro.
2. Quando as usadas são iguais às da resposta, a resposta fica e `vistas` soma as leituras do quadro.
3. A regra "uma leitura da tela não bate com nenhuma da resposta" passa a comparar com `vistas`.

A regra "a usada perdeu e continua na tela" não muda. Nada mais muda. São cerca de três linhas.

## Steps

1. Testes primeiro, no fim do bloco da issue #45 em `testar_firme`:
   - aceita com `clube=1` (0,9) e `posicao`; chega `clube=21` (0,55) e a resposta fica; `posicao` sai, com os dois clubes
     na tela: a resposta fica.
   - a leitura nova continua a reabrir: depois disso, `clube=1` e `clube=99` (0,55), sem `posicao`: a resposta some.
2. Rode sem a correção e cite que o primeiro caso falha.
3. Corrija. Atualize a docstring só se ela ficar errada.
4. Rode `.venv/Scripts/python -m hol.testes --completo`, sem pipe, e leia o exit code.

## Done when

- [x] Vermelho sem a correção, verde com ela, os dois citados.
- [x] Gate com exit 0.
- [x] Só os dois arquivos do escopo mudaram; nenhum teste existente mudou.
