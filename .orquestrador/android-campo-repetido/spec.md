---
title: Android — campo de dica lido duas vezes, igual ao PC
status: approved
created: 2026-12-27
issue: 47
---

# Spec — campo repetido no Android, igual ao PC

## Problema

Quando um campo de dica é lido duas vezes na mesma rodada, o app Android usa a última leitura da tela, não a mais confiável. Ele pode dar uma certeza falsa, manter uma resposta velha ou apagar uma resposta certa. O PC já corrigiu isso no #43 e no #51.

## Users & job to be done

Quem joga no Android (experimental): receber a mesma resposta que o PC dá para a mesma tela.

## Condição medida

Leitura do código em 2026-12-27, em `3a5af4a`:

| Passo | PC | Android |
| --- | --- | --- |
| Leitura que vale no campo | a mais confiável; empate: a última da tela | a última da tela |
| Ordem de descarte | confiança da leitura usada | a menor confiança do campo |
| Campo repetido na conta das três dicas | conta uma vez | conta duas vezes |
| Resposta segurada | regra final do #51 | regra anterior ao #43 |

Nenhum teste acusa: os 58 casos de `analisar` gravados por `android.preparar` não têm campo repetido, e `Firme` não tem caso gravado.

## Escopo

**Dentro:**
- `Ajudante.kt` e `Firme.kt`.
- `android/preparar.py`: casos com campo repetido, para a conta e para `Firme`.
- `AjudanteTest.kt` e `FirmeTest.kt`: comparar esses casos.

**Fora:**
- `hol/`: o PC é a referência e não muda.
- Pontos abertos do #43 e do #51 (entre eles 1 e 9 do #51). O porte os leva iguais.
- `CapturaService.kt`, painel, textos, idiomas, versão, tag e release.
- `Programa.kt` (#49).

## Critérios de aceite

- [ ] **AC-001** — **WHEN** um campo é lido duas vezes **THEN** o Android usa a leitura mais confiável, com as alternativas dela, em qualquer ordem da tela. No empate, usa a última da tela.
- [ ] **AC-002** — **WHEN** nenhuma carta bate e o Android descarta dicas **THEN** o campo repetido entra na ordem uma vez, com a confiança da leitura usada.
- [ ] **AC-003** — **GIVEN** a mesma sequência de leituras **WHEN** há campo repetido **THEN** `Firme` no Android dá, passo a passo, a mesma resposta e a mesma decisão de reler que o PC.
- [ ] **AC-004** — **WHERE** nenhum campo se repete **THEN** os casos de teste que já existem passam sem mudança.
- [ ] **AC-005** — **WHEN** `android.preparar` roda **THEN** ele grava casos com campo repetido para a conta e para `Firme`, e falha se eles faltarem.
- [ ] **AC-006** — **WHEN** os testes novos rodam contra o Kotlin de `3a5af4a` **THEN** eles falham. Com o porte, passam.

## Decisão

- **D1** — De onde vêm os casos de `Firme`: gravar o que `testar_firme` faz no PC, mais sequências sorteadas com semente fixa (escolha do dono).

## Decisões anteriores (não reabrir)

- #43: vale a leitura mais confiável. #51: regra final de `Firme.ler`, no corpo do PR.
- O PC é o oráculo; o Android compara com o que ele gravou.

## Verificação

| AC | Prova |
| --- | --- |
| 001, 002 | casos novos do grupo `analisar`, no emulador |
| 003 | grupo novo `firme`, no emulador |
| 004 | suíte Android inteira no emulador; nenhum caso existente editado |
| 005 | saída de `android.preparar` e as conferências dentro dele |
| 006 | testes novos com os dois `.kt` antigos (vermelho) e com os novos (verde) |

O gate do PC também roda. Ele não prova nada do Kotlin. Nenhuma tela real do jogo entra nesta prova.
