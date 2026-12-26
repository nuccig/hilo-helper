---
title: Motor — responder quando um campo de dica se repete
status: approved
created: 2026-12-25
issue: 38
---

# Spec — campo repetido em `ordem_descarte`

## Problema

Duas dicas da mesma rodada podem ser lidas como o mesmo campo. Se nenhuma carta bate com as dicas, `Motor.prever` pode
levantar `KeyError`. A rodada fica sem resposta.

## Users & job to be done

Quem joga com o app aberto: receber uma resposta em toda rodada lida, também quando a leitura de uma dica falha.

## Condição exata do erro

Medida neste checkout, com `ordem_descarte=["clube", "clube"]`:

| Dicas | Hoje |
| --- | --- |
| `clube` sem carta | responde, `ignoradas == ["clube"]` |
| `clube` e `liga`, os dois sem carta | `KeyError('clube')` |

O erro precisa de outra dica que ainda não bate depois do primeiro descarte. Um teste com uma dica só passa sem a
correção e não prova nada.

## Scope

**In:**
- A lista de descarte de `Motor.prever`, em `hol/motor.py`: cada campo entra uma vez.
- O caso em `hol/testes.py`.

**Out:**
- `android/` e `Motor.kt`. Ficam para a fase Android.
- `hol/app.py`: qual das duas leituras do mesmo campo vale na conta. Hoje vale a última.
- Texto novo, `VERSAO`, `CHANGELOG.md` e release.

## Acceptance criteria

- [ ] **AC-001** — **GIVEN** um campo repetido em `ordem_descarte` e duas dicas que não batem com carta nenhuma
      **WHEN** `prever` roda **THEN** ele devolve uma resposta, e o campo repetido aparece uma vez em `ignoradas`.
- [ ] **AC-002** — **GIVEN** um campo repetido **WHEN** a lista de descarte é montada **THEN** vale a primeira posição
      do campo, a menos confiável, e a ordem dos outros campos não muda.
- [ ] **AC-003** — **GIVEN** `ordem_descarte` sem repetição, ou ausente **WHEN** `prever` roda **THEN** o resultado é o
      de hoje.
- [ ] **AC-004** — **WHEN** `python -m hol.testes --completo` roda **THEN** ele prova AC-001 e AC-002, e falha sem a
      correção.

## Decisões anteriores (não reabrir)

- A issue #38 fixa o comportamento e o lugar da correção. Não há decisão de produto aberta.
- O PR tem base `main`. O merge é da `/fechar-rodada`.

## Verificação

| AC | Prova |
| --- | --- |
| 001, 002, 004 | caso em `testar_leitura`: vermelho sem a correção, verde com ela |
| 003 | comparação de `prever` antes e depois, com ordens sem repetição, sobre a base real; e o gate |
