---
id: 002
title: Reconhecimento das dicas sem trabalho repetido, com o mesmo resultado
status: done
depends_on: [001]
covers: [AC-006, AC-007]
created: 2026-12-30
---

# 002 — Reconhecimento das dicas sem trabalho repetido, com o mesmo resultado

## File scope (disjoint)

`android/app/src/main/kotlin/BancoDicas.kt`, `android/app/src/androidTest/kotlin/BancoDicasTest.kt`.

## Governing skill

none.

## Steps

1. **Tempo por etapa:** `BancoDicas` guarda o tempo da triagem e o da nota fina da última dica (`internal`, como `msOcr` em `Leitor`). `BancoDicasTest` grava a mediana e o máximo de cada uma no logcat.
2. **Triagem:** janelas e normas uma vez por tamanho, e não por bloco de 64. Nenhum vetor novo por modelo. Janelas guardadas por posição do pixel (`janela[i * posicoes + p]`), e o produto como `for (i) { val v = tc[i]; for (p) soma[p] += v * janela[base + p] }`.
3. **Nota fina e `escalar`:** laços por pixel sem `/` e `%` por elemento, contagem de `frente` uma vez por dica.
4. **Cache** dos modelos escalados: só se `escalar` ainda passa de 10% da CPU da nota fina depois do item 3. Com limite de tamanho, seguro para as 4 threads, e medido na primeira leitura e nas seguintes. Senão, não crie, e diga o número no Report.

**Resultado idêntico, bit a bit.** Cada soma de ponto flutuante mantém a mesma ordem, os mesmos tipos e as mesmas conversões: `soma` da triagem em `Float`; `centrar` e `dif` em `Double`; `forma` com `>` (o primeiro máximo ganha). Sem `Math.fma`. Não mude teste de paridade, `TOLERANCIA`, golden nem valor esperado. Se um falha, o Report é `BLOCKED`.

## Acceptance check

- [ ] Hash exato: aplique à mão as sondas de `/tmp/medida-base.patch` (linha `Digital` e `isDebuggable = false`, só x86_64), rode `bash /tmp/digital.sh /tmp/digital-002.txt` e compare com `/tmp/digital-base.txt` (74 linhas, `sort | sha1sum` = `424512e5…`). Depois retire as sondas: `git diff` não pode ter `Digital`, `Etapas` nem `isDebuggable`.
- [ ] `BancoDicasTest`, `AjudanteTest` e `LeitorTest` verdes.
- [ ] Tempos de triagem e nota fina antes e depois, com o mesmo build de medida.

## Context

- Ambiente, comandos e proibições: os da seção Context da task 001.
- Medida: `bash /tmp/medir.sh x 3 "$(cygpath -w <saida>)"` (apague a saída antes: o script acrescenta) (instala o APK já compilado, 3 repetições), depois `.venv/Scripts/python -X utf8 /tmp/resumo.py "$(cygpath -w <saida>)"`. Base: `/tmp/base.txt`. `resumo.py` lê as linhas `Etapas` das sondas.
- Compilar e medir ao mesmo tempo falseia o tempo: um de cada vez.
- São 116 tamanhos, 150 blocos, 945 itens × 4 miniaturas; 9 a 300 posições por tamanho. As imagens de origem têm cerca de 70 × 70.
- Comentário em português, só para o que o código não diz. O menor diff que resolve.
