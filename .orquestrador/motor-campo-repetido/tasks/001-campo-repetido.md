---
id: 001
title: Cada campo entra uma vez na lista de descarte
status: done
depends_on: []
covers: [AC-001, AC-002, AC-003, AC-004]
created: 2026-12-25
---

# Task 001 — a linha `fila` e o teste

## File scope

- `hol/motor.py`
- `hol/testes.py`

## Governing skill

none.

## Steps

1. Teste primeiro, dentro de `testar_leitura` em `hol/testes.py`, perto de `vazia`, com o motor `M`. Uma função nova sem
   registro no `main()` passa em silêncio.
   - Use pelo menos duas dicas que não batem com carta nenhuma, por exemplo `clube` e `liga` com id -1. Com uma dica só
     o teste passa sem a correção (spec, "Condição exata do erro").
   - Prove que o campo repetido sai uma vez em `ignoradas` e na primeira posição dele. A ordem do teste precisa
     distinguir a primeira ocorrência da última, por exemplo `["clube", "liga", "clube", "nacao"]` → `["clube", "liga", "nacao"]`, com três dicas. Com duas, o laço acaba antes do segundo `clube`.
2. Rode `.venv/Scripts/python -m hol.testes --completo` com `motor.py` ainda sem correção. O caso novo tem que falhar
   com `KeyError`. Cite a falha no Report.
3. `hol/motor.py`, a linha `fila` de `prever`: tire os campos repetidos, guarde a primeira ocorrência e mantenha a
   ordem. `dict.fromkeys` faz isso; `set` perde a ordem.
4. Rode `.venv/Scripts/python -m hol.testes --completo`, sem pipe, e leia o exit code.

O menor diff que resolve. Comentários em português, no estilo do arquivo. Não toque em `hol/app.py` nem em `android/`.

## Done when

- [x] Vermelho sem a correção, verde com ela, os dois citados.
- [x] Gate com exit 0.
- [x] Só os dois arquivos do escopo mudaram.
