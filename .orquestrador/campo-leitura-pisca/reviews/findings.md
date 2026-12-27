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

Vai para o body do PR. O revert troca uma resposta velha presa por uma que some quando outra dica sai: a presa é pior.
Há uma regra que resolve os achados 1 e 5: lembrar a leitura fraca só no campo em que a leitura usada ainda é a da
resposta. Medida fora do repositório: os dois casos dão certo e `testar_firme` passa. Não entrou: o teto é de dois fixes.

## Review do fix 2

`code-review high aff5546..HEAD`, em 969e9db. Cinco achados. Nenhum é Critical: nada grava nem expõe dado. O teto foi
atingido, e os de código vão para o body do PR.

| # | Severidade | Local | Achado | `main` | Decisão |
| --- | --- | --- | --- | --- | --- |
| 1 | important | `Firme.ler` | O mesmo achado 1, visto de novo. | mantém a resposta | PR, teto |
| 9 | important | `Firme.reler` | Três campos lidos, a tela mexendo, e um quadro de troca com o clube antigo e o novo, mais fraco: a resposta fica e a releitura para. Se só o círculo antigo sai depois, a miniatura muda 0,2 a 0,4 (limite 1,2) e a resposta velha fica. | relê na hora; com a tela parada, também para | PR, teto; a branch piora |
| 10 | pre_existing | `Firme.ler` | Resposta aceita num quadro com duas cartas misturadas: fica depois que o clube antigo sai. | igual, nas duas formas medidas | PR, sem fix; é o achado 7 do #43 |
| 11 | nit | `hol/testes.py` | Nenhum teste fixa o achado 1. | | PR, sem fix |
| 12 | nit | `memory/state.md` | A linha do fix citava a task 002. | | corrigido pelo controller |

A medida do achado 9 usa as telas desenhadas da demonstração, não o jogo.
