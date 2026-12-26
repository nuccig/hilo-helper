---
id: 003
title: Firme volta a comparar todas as leituras
status: todo
depends_on: [002]
covers: [AC-006, AC-007, AC-008]
created: 2026-12-26
---

# Task 003 — fix: revert origin/main em `Firme.dicas` e na comparação

## File scope

- `hol/app.py`
- `hol/testes.py`

## Governing skill

none.

## Contexto

`reviews/findings.md`, achados 4, 5 e 6. O fix da task 002 passou a comparar só as leituras usadas. Isso criou duas
bordas que a `main` não tem. Reverta esse trecho à `main`; não some lógica em volta dele.

## Steps

1. Testes primeiro, em `testar_firme`:
   - achado 4: aceita com `clube=1` (0,9), `liga=5` (0,9), `posicao`. Depois `clube=1` (0,9), `clube=99` (0,55), `posicao`:
     a resposta reabre, porque `clube=99` é novo na resposta.
   - achado 5: aceita com `clube=1` (0,60), `clube=21` (0,55), `posicao`. Depois `clube=1` (0,51) e `clube=21` (0,95) com
     alternativa 1: reabre.
   - achado 6: `clube=1` (0,60) fixo, `clube=21` alterna entre 0,59 e 0,61, `posicao`: uma resposta sai depois do prazo.
2. Rode os três sem o fix e cite que falham.
3. `hol/app.py`, em `Firme`:
   - `dicas` volta ao que é na `main` (`git show origin/main:hol/app.py`): todas as leituras reconhecidas. `lida` e a
     comparação "leitura nova na resposta" voltam a usar essa lista, com a expressão da `main`.
   - A contagem contra `DICAS`, em `ler` e em `reler`, conta campos distintos.
   - Regra nova, uma só: a resposta também reabre quando a leitura usada nela continua na tela e perdeu. Continua na tela
     = outra leitura do mesmo campo tem o `valor` dela. Perdeu = o `valor` da leitura usada agora é outro. Compare o
     `valor`, não as alternativas. Uma leitura só, em dúvida (18 com alternativa 215, depois 215 com alternativa 18),
     continua a não reabrir.
   - Tire o que sobrar sem uso (`valores`, `trocou`) se a regra couber em `ler`.
4. Os casos da task 002 e os antigos continuam verdes, sem mudar.
5. Rode `.venv/Scripts/python -m hol.testes --completo`, sem pipe, e leia o exit code.

O resultado deve ter menos código que o de agora em `hol/app.py`. Não toque em outros arquivos.

## Done when

- [ ] Vermelho sem o fix, verde com ele, os dois citados.
- [ ] Gate com exit 0.
- [ ] Só os dois arquivos do escopo mudaram.
