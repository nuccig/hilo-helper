---
id: 005
title: Do quadro ao conselho
status: pending
depends_on: [002, 003, 004]
covers: [AC-001, AC-002, AC-003, AC-005, AC-006, AC-007]
ears_pattern: WHEN/THEN
created: 2026-12-25
---

# Task 005 — Leitor e Ajudante

## Goal

Um quadro entra em `Ajudante.analisar` e sai o mesmo conselho do PC.

## File scope (disjoint)

- `android/app/src/main/kotlin/Leitor.kt` (com `Dica` e `Leitura`; `Caixa` já existe em `Ocr.kt`)
- `android/app/src/main/kotlin/Ajudante.kt` (com `Conselho`)
- `android/app/src/androidTest/kotlin/LeitorTest.kt`, `AjudanteTest.kt`

## Governing skill

none

## Steps

1. Porte o resto de `hol/visao.py`: `area_util`, `_parece_texto`, `_linha_rotulos`, `_placar`, `_recorde`, `_pulos`,
   `_pergunta`, `_valores`, `_cabecalho`, `_circulos`, `_recorte_dica`, `_notas` com memória, `_ler_dica`, `ler`,
   `aquecer`. Fora: `desenhar`.
2. Porte `Ajudante.analisar` e `Conselho` de `hol/app.py`. Avisos são chaves, sem texto de tela.
   Fora: `rotulo`, `detalhe`, `explicar_fim`, `Runs`, `Firme`.
3. O Hough de `_circulos` entra como parâmetro com padrão, para o teste injetar candidatos como `testar_circulos` faz.

## Acceptance check

- [ ] 39 recortes: campo, valor e alternativas iguais; nota até 0,01.
- [ ] 16 recortes de clube sem o clube na base: mesma resposta do PC.
- [ ] 3 rodadas da demo: veredito, lado, certeza, status, valor atual, nome, overall, posição, números, dicas e avisos
      iguais; chance até 1e-6; círculos até 1,5 px.
- [ ] Quadro com barras pretas e quadro de 1080 px (`rodada-celular`): recorte útil, círculos e resposta iguais.
- [ ] Casos de placar, recorde, pulos, rótulos e círculos iguais.
- [ ] `analisar` com leitura pronta: ao menos um caso com certeza, um com dica descartada, um sem dica e um dividido.
- [ ] O Report traz o tempo de `analisar` por rodada no emulador.

## Context

Leia `../CONTEXTO.md`. As dicas são reconhecidas numa thread enquanto o OCR trabalha (`_adiantar`): mantenha.
