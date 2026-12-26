# Findings — campo-leitura-confiavel

`code-review high origin/main...HEAD`, em cd2e3ec. Três achados, todos reproduzidos na `main` e na branch, com leituras
montadas à mão. Nenhum passa na régua do fix.

| # | Severidade | Local | Achado | Decisão |
| --- | --- | --- | --- | --- |
| 1 | important no review | `hol/app.py:141`, com `Firme` | A leitura mais confiável pode trocar entre dois quadros. `Firme` compara campo e valores, sem a confiança, e segura a primeira resposta. Exemplo: `clube=1` (0,53) e `clube=21` (0,52), depois `clube=21` (0,60). A tela fica em ABAIXO com certeza. | PR, sem fix |
| 2 | pre_existing | `hol/app.py:164` | Duas leituras do mesmo campo quase empatadas ainda dão certeza. Exemplo: `clube=21` (0,53) e `clube=1` (0,52), `posicao=ST`: ACIMA com certeza. Só com `clube=1` o certo é PULAR. | PR, sem fix |
| 3 | pre_existing | `hol/app.py:362` | `Firme` conta o campo repetido como duas das três dicas. A resposta sai na primeira leitura parada, e a releitura periódica para. | PR, sem fix |

## Por que o achado 1 não entra no fix

- Com `clube=1` antes de `clube=21` na tela, a `main` dá PULAR e a branch dá a certeza falsa. Nessa ordem, a branch piora.
- Com a ordem inversa, a `main` dá a mesma certeza falsa em todos os quadros, e também a segura. A branch dá o mesmo na
  tela. A troca é de qual ordem erra, não um tipo novo de erro.
- A resposta aceita usa a leitura de maior confiança do quadro aceito. Os AC continuam provados.
- A correção muda `Firme`, que a spec aprovada deixa fora. Ela também pode fazer a resposta oscilar com o ruído da
  confiança, o que `Firme` existe para impedir. É decisão do dono.
