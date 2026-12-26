---
title: App — vale a leitura mais confiável de um campo repetido
status: approved
created: 2026-12-26
issue: 42
---

# Spec — campo de dica lido duas vezes com valores diferentes

## Problema

Duas dicas da mesma rodada podem ser lidas como o mesmo campo, com valores diferentes. Hoje vale a última da tela, mesmo
quando a leitura dela é a menos confiável. A pessoa pode receber uma certeza falsa.

## Users & job to be done

Quem joga com o app aberto: receber a resposta da leitura mais confiável.

## Condição exata do erro

Medida neste checkout, em 2026-12-26, com a base real e a carta Richards 80 (CB, PHY 78):

| Leituras, na ordem da tela | Hoje | Certo |
| --- | --- | --- |
| `clube=21` (0,95), `clube=1` (0,51), `posicao=LW` (0,90), PHY 78 | ABAIXO com certeza, por `clube=1` (2 cartas) | PULAR, por `clube=21` (38 cartas) |
| As mesmas, com `clube=1` antes de `clube=21` | PULAR, só por `posicao=LW` (506 cartas): `clube` sai primeiro | PULAR, por `clube=21` (38 cartas) |
| `clube=21` (0,95), `liga=-1` (0,70) e um segundo `clube` (0,51) | descarta `clube`, depois `liga` | descarta só `liga` |

A ordem da tela decide se a certeza falsa aparece. As duas ordens dão um resultado errado. Nenhuma carta bate com
`clube=21` e `posicao=LW`: o certo descarta `posicao`, e o aviso de dica ignorada que já existe aparece.

## Scope

**In:**
- `Ajudante.analisar`, em `hol/app.py`: qual leitura de um campo repetido entra na conta, e com qual confiança o campo
  entra na ordem de descarte.
- `Firme`, em `hol/app.py` (emenda de 26/12, aprovada pelo dono): a resposta acompanha a leitura usada.
- Os casos novos em `hol/testes.py`.

**Out:**
- Aviso à pessoa e frase nova. Decisão do dono, comentada na issue em 26/12.
- `hol/motor.py`, `hol/painel.py` e o registro. O painel continua a mostrar todas as dicas lidas.
- `android/`. A cópia em Kotlin fica para a fase Android.
- `VERSAO`, `CHANGELOG.md` e release.

## Acceptance criteria

- [x] **AC-001** — **GIVEN** duas leituras do mesmo campo com valores e confianças diferentes **WHEN** `analisar` roda
      **THEN** a conta usa a de maior confiança, com as alternativas dela, em qualquer ordem da tela.
- [x] **AC-002** — **GIVEN** um campo repetido e nenhuma carta que bate com as dicas **WHEN** o descarte começa **THEN** o
      campo entra na ordem com a confiança da leitura usada. Uma dica de confiança menor sai antes dele.
- [x] **AC-003** — **GIVEN** uma leitura sem campo repetido **WHEN** `analisar` roda **THEN** o resultado é o de hoje.
- [x] **AC-004** — **WHEN** um campo se repete **THEN** nenhum aviso novo aparece, e `hol/idiomas/` não muda.
- [ ] **AC-006** — **GIVEN** uma resposta aceita com um campo repetido **WHEN** outra leitura da mesma pergunta traz as
      duas leituras do campo e a mais confiável é outra **THEN** a resposta reabre, e a nova é aceita pelas regras de hoje.
- [ ] **AC-007** — **GIVEN** uma resposta aceita com um campo repetido **WHEN** só a confiança muda e a leitura usada é a
      mesma, ou a leitura usada saiu da tela **THEN** a resposta fica.
- [ ] **AC-008** — **WHILE** um campo se repete **THEN** ele conta como uma das três dicas: a resposta sai depois do prazo
      de insistir (1,2 s), e a tela parada continua a ser relida, como quando falta uma dica.
- [x] **AC-005** — **WHEN** `python -m hol.testes --completo` roda **THEN** ele prova AC-001 e AC-002, e falha sem a
      correção.

## Decisões anteriores (não reabrir)

- A issue #42 fixa o comportamento, o lugar da correção e o silêncio sobre a leitura que ficou fora.
- Confianças iguais: vale a última da tela, como hoje. A issue não trata desse caso.
- Emenda de 26/12: o dono escolheu corrigir `Firme` neste PR. Risco aceito: com duas confianças quase iguais, o ruído
  pode fazer a resposta oscilar.
- O PR tem base `main`. O merge é da `/fechar-rodada`.

## Verificação

| AC | Prova |
| --- | --- |
| 001, 002, 005 | caso em `testar_leitura`: vermelho sem a correção, verde com ela |
| 003 | comparação de `analisar` antes e depois, com dicas sem campo repetido, sobre a base real; e o gate |
| 006, 007, 008 | casos em `testar_firme`: vermelhos sem a correção onde o comportamento muda, verdes com ela |
| 004 | `avisos` no caso novo; diff só nos dois arquivos do escopo |
