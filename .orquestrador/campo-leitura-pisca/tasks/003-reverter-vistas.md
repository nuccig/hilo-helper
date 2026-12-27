---
id: 003
title: Prender em teste que a resposta velha não fica depois de um pulo
status: done
depends_on: [002]
covers: [AC-007, AC-008]
created: 2026-12-27
---

# Task 003 — fix 2: revert 1e1730b

O controller já voltou `hol/app.py` e `hol/testes.py` a 1e1730b com `git checkout`. O código da task 002 saiu. A task 002
não vale mais. Achado 5 em `reviews/findings.md`.

## File scope

- `hol/testes.py`, só `testar_firme`, só linhas novas. `hol/app.py` não muda.

## Steps

1. No fim do bloco da issue #45 em `testar_firme`, um caso: aceita com `clube=1` (0,9), `liga=5` e `posicao`. Chega
   `clube=21` (0,55), com as outras três: a resposta fica. Depois `clube=21` (0,95), `liga=5` e `posicao`, sem `clube=1`:
   a resposta some. Na leitura seguinte, igual, sai uma resposta nova.
2. Prove que o caso testa algo: por um momento, recoloque a regra da task 002 em `Firme` e cite que ele falha. Desfaça
   por cópia de backup, nunca com git, e confira que `git diff HEAD~0 -- hol/app.py` mostra só a volta a 1e1730b
   (`git diff 1e1730b -- hol/app.py` vazio).
3. Rode `.venv/Scripts/python -m hol.testes --completo`, sem pipe, e leia o exit code.

## Done when

- [x] `git diff 1e1730b -- hol/app.py` vazio.
- [x] O caso novo falha com a regra da task 002 e passa sem ela.
- [x] Gate com exit 0.
