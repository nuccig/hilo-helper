---
id: 004
title: Escudos, bandeiras e tipos de carta
status: pending
depends_on: [001]
covers: [AC-001, AC-005]
ears_pattern: WHEN/THEN
created: 2026-12-25
---

# Task 004 — BancoDicas

## Goal

`BancoDicas.identificar` dá os mesmos candidatos e notas que o PC.

## File scope (disjoint)

- `android/app/src/main/kotlin/BancoDicas.kt`
- `android/app/src/androidTest/kotlin/BancoDicasTest.kt`

## Governing skill

none

## Steps

1. Porte `BancoDicas` de `hol/visao.py` com todas as constantes: carga na mesma ordem (pasta e depois referências,
   por grupo), `_normalizar`, `_escalar`, `_triagem`, `_nota`, `_mesmo_desenho`, `identificar`.
2. As imagens vêm de uma pasta (`File`, no formato do pacote de cartas) e as referências dos assets do app.
3. Guarde as miniaturas; escale os 8 tamanhos finos só para os finalistas.
4. Triagem em paralelo, 4 threads, laços simples sobre `FloatArray`.
5. Para o teste sem o clube: um parâmetro interno com os itens cuja nota fina é -1, como o `rgba[i] = []` do PC.

## Acceptance check

- [ ] Nos 39 recortes: o primeiro colocado é igual e a nota dele difere até 0,01; do 2º ao 5º, as notas diferem até
      0,01 posição a posição (dois candidatos com notas mais próximas que isso podem trocar de lugar).
- [ ] Nos 9 desenhados: mesmo resultado, inclusive ouro/bronze em dúvida.
- [ ] Nos recortes de clube sem o clube: a melhor nota difere até 0,01.
- [ ] A triagem em bloco dá a mesma nota que `_nota` nas miniaturas, até 1e-3 (como em `testar_leitura`), numa amostra.
- [ ] O Report traz o tempo de carga da base, o tempo por dica e a memória Java usada depois da carga.

## Context

Leia `../CONTEXTO.md`. Detalhes numéricos deste arquivo: `np.percentile` interpola linearmente; `np.median` de quantidade
par é a média dos dois do meio; `frente_mini` é o `resize` uint8 com `INTER_AREA` e depois `> 0`; há PNG de 3 canais na base
(146 de 944), que ganham alfa 255.
