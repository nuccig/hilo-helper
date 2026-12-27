# Findings — campo-leitura-pisca

`code-review high origin/main...HEAD`, em 8d02092. Quatro achados.

| # | Severidade | Local | Achado | Decisão |
| --- | --- | --- | --- | --- |
| 1 | important | `Firme.ler` | Com a resposta na tela, uma leitura mais fraca chega e fica. Depois outra dica sai da tela: a resposta some e, 1,2 s depois, volta outra sem essa dica. A `main` mantém a resposta. | fix 1, task 002: regressão contra a `main`. Reproduzido com três e com quatro círculos. Reaberto pelo fix 2; vai para o PR |
| 2 | pre_existing | `Firme.ler` | A leitura usada mantém o valor, mas a alternativa dela pisca ({1} e {1, 7}): nenhuma resposta sai. A `main` faz o mesmo. | PR, sem fix |
| 3 | nit | `hol/testes.py` | Nenhum caso novo tem três campos distintos e uma quarta leitura que pisca. | PR, sem fix: fora da régua |
| 4 | nit | `memory/verify-001.log` | O log diz "nenhuma rodada ficou sem resposta", mas 296 ficaram sem resposta nas duas versões. | texto do log corrigido pelo controller |

## Review do fix 1

`code-review high 1e1730b..HEAD`, em aff5546. Quatro achados.

| # | Severidade | Local | Achado | Decisão |
| --- | --- | --- | --- | --- |
| 5 | important | `Firme.ler`, `vistas` | Depois de um pulo, um quadro com o clube antigo e o novo faz o novo contar como já visto. O antigo sai e a resposta da carta anterior fica presa. | fix 2: revert 1e1730b, task 003. O revert reabre o achado 1 |
| 6 | pre_existing | `Firme.ler` | Outra dica sai e só depois a leitura fraca chega: a resposta some. A `main` faz o mesmo. | PR, sem fix |
| 7 | nit | `hol/testes.py` | Falta o caso do achado 5. | fix 2, task 003 |
| 8 | nit | `memory/verify-002.log` | A frase sobre o pulo não diz a sequência testada. | o verify 003 substitui o log |

## Achado 1, reaberto pelo revert

Vai para o body do PR. Os dois erros se excluem com esta regra: lembrar a leitura fraca prende a resposta velha; não
lembrar faz a resposta sumir quando outra dica sai. Uma resposta errada e parada é pior que uma que some.
