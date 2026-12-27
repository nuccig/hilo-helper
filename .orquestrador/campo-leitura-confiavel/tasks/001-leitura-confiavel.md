---
id: 001
title: Campo repetido usa a leitura de maior confiança
status: done
depends_on: []
covers: [AC-001, AC-002, AC-003, AC-004, AC-005]
created: 2026-12-26
---

# Task 001 — `Ajudante.analisar` e o teste

## File scope

- `hol/app.py`
- `hol/testes.py`

## Governing skill

none.

## Steps

1. Teste primeiro, dentro de `testar_leitura` em `hol/testes.py`, perto do caso "Campo repetido na ordem de descarte". Uma
   função nova sem registro no `main()` passa em silêncio. O ajudante `aconselhar` fixa a confiança em 0,9: o caso novo
   precisa de confiança por dica. Não mude as chamadas que já existem.
   - AC-001: `phy`, 78, `clube=21` (0,95), `clube=1` (0,51), `posicao=LW` (0,90). Sem a correção sai ABAIXO com
     certeza. Com ela: PULAR, sem certeza, `usadas["clube"] == 21`. Teste as duas ordens da tela.
   - AC-001, alternativas: a leitura usada leva as alternativas dela, e nunca as da outra.
   - AC-002: `clube=21` (0,95), `clube=1` (0,51), `liga=-1` (0,70). Com a correção, `ignoradas == ["liga"]` e
     `usadas == {"clube": 21}`. Sem ela, `clube` sai primeiro.
   - AC-004: campo repetido sem descarte dá `avisos == []`. No caso do AC-001 aparece só `aviso.ignoradas` de `posicao`, que já
     existe.
2. Rode `.venv/Scripts/python -m hol.testes --completo` com `app.py` ainda sem correção. O caso novo tem que falhar. Cite
   a falha no Report. Confira que o AC-002 também falha sozinho sem a correção, não só o AC-001.
3. `hol/app.py`, em `analisar`: escolha uma leitura por campo antes de montar `dicas` e `ordem`. As duas saem dessa
   escolha. Confianças iguais: vale a última da tela, como hoje. A ordem dos campos em `dicas` continua a da tela.
   `n_desc` continua a contar só as dicas não reconhecidas: uma leitura que ficou fora não é "desconhecida".
4. Rode `.venv/Scripts/python -m hol.testes --completo`, sem pipe, e leia o exit code.

O menor diff que resolve. Comentários em português, no estilo do arquivo. Não toque em `hol/motor.py`, `hol/painel.py`,
`hol/idiomas/` nem em `android/`.

## Done when

- [x] Vermelho sem a correção, verde com ela, os dois citados.
- [x] Gate com exit 0.
- [x] Só os dois arquivos do escopo mudaram.
