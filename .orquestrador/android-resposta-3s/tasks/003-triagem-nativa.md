---
id: 003
title: Triagem em código nativo, sob a regra de parada
status: pending
depends_on: [002]
covers: [AC-008]
created: 2026-12-30
---

# 003 — Triagem em código nativo, sob a regra de parada

## Goal

Tentar a triagem com o OpenCV nativo e decidir, pelos números, se ela entra.

## File scope (disjoint)

`android/app/src/main/kotlin/BancoDicas.kt`. Nenhum teste muda.

## Por que a triagem

Medida depois da 002, mediana dentro da leitura (`AjudanteTest`): triagem 342 a 350 ms, nota fina 201 a 206 ms. Sozinha: 120 e 162 ms. A diferença da triagem entre os dois casos sugere laço Kotlin ainda não compilado pelo ART nas primeiras rodadas, além da disputa de CPU. Código nativo não tem esse aquecimento.

## Steps

1. Troque só o produto janela × modelo (`soma`) por uma chamada nativa. Candidatos: `Core.gemm` por bloco (modelos × janelas, uma matriz de cada lado, `CV_32F`); `Mat.dot`; `Imgproc.matchTemplate` nas miniaturas. Comece pelo `gemm`. Pare no primeiro que ganha com folga. A média, as normas, o primeiro máximo e os descontos ficam como estão.
2. Todo `Mat` é solto, também quando a tarefa lança.
3. Rode os testes de paridade: `BancoDicasTest`, `AjudanteTest`, `LeitorTest`.
4. Meça com o mesmo build de medida, 3 repetições, contra o código da 002 medido na mesma sessão do emulador.

**Regra de parada.** Entra só se as duas valem:
- todos os testes de paridade passam sem mudar golden, `TOLERANCIA` nem valor esperado;
- a triagem na leitura inteira cai pelo menos 20% e `analisar` não piora.

Senão, restaure o arquivo da 002 e devolva os números com `STATUS: PASS` e a decisão "não entra". Não reduza finalistas nem tamanhos: a nota fina não é a etapa mais pesada.

## Acceptance check

- [ ] Os tempos das duas versões, na mesma sessão, e a decisão pela regra.
- [ ] O hash de cada `identificar` (sondas da 002): quantas das 74 linhas mudam, e se mudou o primeiro colocado ou só os bits das notas.
- [ ] Os testes de paridade verdes no código que fica.
- [ ] `git diff` sem sondas e sem `isDebuggable`.

## Context

- Ambiente, comandos e proibições: seção Context da task 001. Medida, hash e sondas: Acceptance check e Context da task 002.
- Compilar e medir ao mesmo tempo falseia o tempo: um de cada vez.
- Comentário em português, só para o que o código não diz. O menor diff que resolve.
