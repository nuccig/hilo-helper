---
id: 001
title: No Mac, só avisar de release com o arquivo de Mac
status: done
depends_on: []
covers: [AC-001, AC-002, AC-003, AC-004]
created: 2026-12-25
---

# Task 001 — `programa_novo` e o teste

## File scope

- `hol/rede.py`
- `hol/testes.py`

## Governing skill

none.

## Steps

1. Teste primeiro, dentro de `testar_rede` em `hol/testes.py` (já registrada no `main()`; função nova sem registro
   passa em silêncio). Troque `rede._abrir` por uma resposta falsa em bytes e force `pastas.EH_MAC` em **todos** os
   casos: o CI roda os testes no Windows e no macOS. Restaure os dois num `finally`.
   - A resposta falsa segue a forma real da API: `tag_name` (`vX.Y.Z`) e `assets`, cada um com `name`, `digest`
     (`sha256:...`) e `browser_download_url`. A tag deriva de `VERSAO`, sempre mais nova, para não vencer.
   - Mac sem o zip: `None`. Mac com o zip: o mesmo dict de hoje, igual ao do Windows. Windows: o mesmo dict com e sem
     o zip. Compare o dict inteiro.
2. Rode `.venv/Scripts/python -m hol.testes` com `rede.py` ainda sem correção. O caso Mac sem o zip tem que falhar.
   Cite a falha no Report.
3. `hol/rede.py`: constante com o nome do arquivo de Mac ao lado de `INSTALADOR`. Em `programa_novo`, depois da
   comparação de versão, devolva `None` quando `pastas.EH_MAC` e o release não tem esse arquivo. Leia `pastas.EH_MAC`
   na chamada. O dict devolvido não muda. Atualize a docstring.
4. Rode `.venv/Scripts/python -m hol.testes --completo`, sem pipe, e leia o exit code.

O menor diff que resolve. Comentários em português, no estilo do arquivo.

## Done when

- [x] Vermelho sem a correção, verde com ela, os dois citados.
- [x] Gate com exit 0.
- [x] Só os dois arquivos do escopo mudaram.
