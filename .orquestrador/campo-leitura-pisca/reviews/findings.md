# Findings — campo-leitura-pisca

`code-review high origin/main...HEAD`, em 8d02092. Quatro achados.

| # | Severidade | Local | Achado | Decisão |
| --- | --- | --- | --- | --- |
| 1 | important | `Firme.ler` | Com a resposta na tela, uma leitura mais fraca chega e fica. Depois outra dica sai da tela: a resposta some e, 1,2 s depois, volta outra sem essa dica. A `main` mantém a resposta. | fix 1, task 002: regressão contra a `main`. Reproduzido com três e com quatro círculos. Corrigido. |
| 2 | pre_existing | `Firme.ler` | A leitura usada mantém o valor, mas a alternativa dela pisca ({1} e {1, 7}): nenhuma resposta sai. A `main` faz o mesmo. | PR, sem fix |
| 3 | nit | `hol/testes.py` | Nenhum caso novo tem três campos distintos e uma quarta leitura que pisca. | PR, sem fix: fora da régua |
| 4 | nit | `memory/verify-001.log` | O log diz "nenhuma rodada ficou sem resposta", mas 296 ficaram sem resposta nas duas versões. | texto do log corrigido pelo controller |
