# Findings — android-campo-repetido

Review: `code-review high origin/fase/27-android...HEAD`, em `5fd729b`. O review leu o Kotlin linha a linha contra `hol/app.py` e não achou divergência. Ele quebrou a regra do PC de 9 formas; o grupo `firme` acusou as 9.

Régua: entra no fix o que quebra um AC, grava dado errado, regride ou expõe dado. Os achados 1 a 6 estão na regra do PC. Corrigir só no Android quebra o AC-003, e a spec aprovada os deixa fora. "Novo no Android" = o Kotlin de `3a5af4a` não fazia isso.

| # | Severidade | Onde | Achado | No PC | Novo no Android | Decisão |
| --- | --- | --- | --- | --- | --- | --- |
| 1 | important | `Firme.kt:33` | Depois de um pulo, um quadro com o clube velho e o novo, mais fraco, mantém a resposta e para de reler. Exige quatro leituras num quadro | #51, ponto 9 | sim | aberto, igual ao PC |
| 2 | pre-existing | `Ajudante.kt:85` | Duas leituras quase iguais de um campo ainda podem dar certeza | #43, ponto 2 | não | aberto, igual ao PC |
| 3 | pre-existing | `Firme.kt:35` | Resposta aceita num quadro que mistura duas cartas fica depois que a dica velha sai | #43, ponto 7; #51, ponto 10 | não | aberto, igual ao PC |
| 4 | pre-existing | `Firme.kt:47` | A alternativa da leitura usada pisca: sem resposta | #51, ponto 2 | não | aberto, igual ao PC |
| 5 | important | `Firme.kt:36` | Duas confianças quase iguais se alternam: a resposta some e volta | #43, risco aceito pelo dono | sim | aberto, igual ao PC |
| 6 | pre-existing | `Firme.kt:35` | Chega uma leitura mais fraca e depois outra dica sai: a resposta some por 1,2 s e volta sem ela | #51, ponto 1 | não: o antigo apagava antes, na chegada da leitura fraca | aberto, igual ao PC |
| 7 | pre-existing | `Painel.kt:481` | O cartão desenha as duas leituras de um campo repetido como se as duas valessem | igual (`hol/painel.py:401`) | não | aberto; painel fora do escopo |

Fix: nenhum. Nenhum achado é erro do porte.
