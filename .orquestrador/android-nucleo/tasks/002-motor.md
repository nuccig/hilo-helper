---
id: 002
title: A conta em Kotlin
status: pending
depends_on: [001]
covers: [AC-003]
ears_pattern: WHEN/THEN
created: 2026-12-25
---

# Task 002 — Motor

## Goal

`Motor` carrega `cartas.json` e responde `prever` e `identificar` como `hol/motor.py`.

## File scope (disjoint)

- `android/app/src/main/kotlin/Motor.kt`
- `android/app/src/androidTest/kotlin/MotorTest.kt`

## Governing skill

none

## Steps

1. Porte `Motor`, `Previsao`, `sem_acento`, `classe_raridade` e os pesos padrão. As colunas vêm de `colunas`, pelo nome.
2. Fora do escopo: `chance_da_carta` (#23).
3. Compare com o golden da conta: `prever` (contagens, usadas, ignoradas na ordem, empates, única, chance com 1e-6)
   e `identificar` (mesmo id de carta).

## Acceptance check

- [ ] Toda a grade de `prever` e de `identificar` bate, com a contagem do manifesto.
- [ ] A grade tem ao menos um caso de cada: valor único, lista, dica descartada, sem dica, empate > 0, uma carta só.

## Context

Leia `../CONTEXTO.md`. Entre cartas de mesmo peso, a ordem dos `exemplos` do numpy não é estável: compare só o conjunto
de pesos, ou deixe `exemplos` fora do porte se nada o usar no Android.
