---
id: 001
title: Os seis achados do PR #35 no leitor
status: pending
depends_on: []
covers: [AC-001, AC-002, AC-003, AC-004, AC-005, AC-006]
ears_pattern: WHEN/THEN
created: 2026-12-25
---

# Task 001 — Os seis achados do PR #35 no leitor

## Goal

O leitor aguenta ser usado por um serviço: troca de base, fechamento e interrupção no meio de uma leitura.

## File scope (disjoint)

- `android/app/src/main/kotlin/Leitor.kt`, `Ajudante.kt`, `Ocr.kt`, `BancoDicas.kt`
- `android/app/src/androidTest/kotlin/LeitorTest.kt`, `AjudanteTest.kt`, `OcrTest.kt`, `BancoDicasTest.kt`

## Governing skill

Nenhuma.

## Steps

Escreva cada teste antes da correção e veja-o falhar pelo motivo certo. Quando a falha é um crash nativo, o teste pode provar a ordem (o `close` espera a leitura).

1. `Leitor.kt:96`: `recarregar` cria o banco novo antes de fechar o antigo. Se a carga falha, o antigo fica.
   `Ajudante.recarregar` tem a mesma regra: base e banco trocam juntos, ou nenhum troca. Uma pasta sem imagens também conta como falha.
2. `Leitor.kt:243`: `ler`, `aquecer`, `recarregar` e `close` não correm ao mesmo tempo. Um lock só resolve. Leitura depois de fechado dá erro claro, não crash nativo.
   `Ajudante.analisar` e `recarregar` também não podem misturar motor novo com leitura antiga.
3. `Leitor.kt:238`: no `finally`, a thread das dicas sempre termina antes de `img.release()`, mesmo com a thread interrompida. A interrupção volta para a thread no fim.
4. `Ajudante.kt:26`: se o construtor falha depois do OCR (falta `cartas.json`, falta a pasta `assets`), as sessões e o banco já abertos fecham. O mesmo vale dentro de `Leitor` e de `Ocr`.
5. `Leitor.kt:190`: quadro que não é `CV_8UC3` é recusado com `require` e mensagem clara.
6. `Ocr.kt:354`: `close` duas vezes não lança, em `Ocr`, `BancoDicas`, `Leitor` e `Ajudante`.

## Acceptance check

- [ ] Um teste por item acima, e cada um falha sem a correção. Escreva no Report qual falha apareceu.
- [ ] Todos os testes da #20 seguem verdes: conte antes e depois.

## Context

- `CONTEXTO.md` desta run. Não mexa em `Motor.kt`: a #38 cuida dele.
- `BancoDicas` aceita hoje uma pasta sem imagens. As referências do app continuam no banco, então conte as imagens que vieram da pasta.
