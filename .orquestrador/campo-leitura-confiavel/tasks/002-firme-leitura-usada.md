---
id: 002
title: Firme acompanha a leitura usada de um campo repetido
status: done
depends_on: [001]
covers: [AC-006, AC-007, AC-008]
created: 2026-12-26
---

# Task 002 — `Firme` e o teste

## File scope

- `hol/app.py`
- `hol/testes.py`

## Governing skill

none.

## Contexto

`reviews/findings.md`, achados 1 e 3. `Firme.dicas` monta pares (campo, valores) de todas as leituras, sem a confiança.
Uma troca da leitura usada fica invisível, e o campo repetido conta como duas das três dicas (`DICAS`).

## Steps

1. Testes primeiro, em `testar_firme`. O `ler` local fixa a confiança em 0,9: os casos novos precisam de confiança por
   dica. As chamadas que já existem não mudam.
   - AC-006: `clube=1` (0,60), `clube=21` (0,55), `posicao`; aceita depois do prazo. Depois `clube=1` (0,51) e
     `clube=21` (0,95): a resposta some, e a nova é aceita depois do prazo. Teste as duas ordens da tela.
   - AC-007: só a confiança muda e a usada é a mesma: a resposta fica. A leitura usada sai da tela e sobra a fraca: a
     resposta fica (é a animação de saída, o mesmo caso de "dica saindo da tela não troca a resposta").
   - AC-008: com um campo repetido e `parada=True`, a primeira leitura não é aceita, e `reler` é finito depois de aceita.
2. Rode os casos sem a correção e cite quais falham.
3. `hol/app.py`: a escolha de uma leitura por campo já existe em `analisar`. Extraia-a para uma função única, usada por
   `analisar` e por `Firme`. Não a escreva duas vezes. `Firme` compara e conta as leituras usadas. A resposta reabre
   quando a leitura usada é nova na resposta, como hoje, ou quando a leitura usada antes continua na tela e perdeu para
   outra. Compare os valores com as alternativas: França/Nova Caledônia em dúvida continua a ser a mesma leitura.
4. Rode `.venv/Scripts/python -m hol.testes --completo`, sem pipe, e leia o exit code.

O menor diff que resolve. Comentários em português, no estilo do arquivo. `Firme` com campos sem repetição se comporta
como hoje. Não toque em outros arquivos.

## Done when

- [x] Vermelho sem a correção, verde com ela, os dois citados.
- [x] Gate com exit 0.
- [x] Só os dois arquivos do escopo mudaram.
