# Findings — campo-leitura-confiavel

`code-review high origin/main...HEAD`, em cd2e3ec. Três achados, todos reproduzidos na `main` e na branch, com leituras
montadas à mão. O dono decidiu o achado 1 em 26/12: corrigir neste PR.

| # | Severidade | Local | Achado | Decisão |
| --- | --- | --- | --- | --- |
| 1 | important no review | `hol/app.py:141`, com `Firme` | A leitura mais confiável pode trocar entre dois quadros. `Firme` compara campo e valores, sem a confiança, e segura a primeira resposta. Exemplo: `clube=1` (0,53) e `clube=21` (0,52), depois `clube=21` (0,60). A tela fica em ABAIXO com certeza. | fix 1, task 002 |
| 2 | pre_existing | `hol/app.py:164` | Duas leituras do mesmo campo quase empatadas ainda dão certeza. Exemplo: `clube=21` (0,53) e `clube=1` (0,52), `posicao=ST`: ACIMA com certeza. Só com `clube=1` o certo é PULAR. | PR, sem fix |
| 3 | pre_existing | `hol/app.py:362` | `Firme` conta o campo repetido como duas das três dicas. A resposta sai na primeira leitura parada, e a releitura periódica para. | fix 1, task 002: sem releitura, o fix do achado 1 não age na tela parada |

## Achado 1, medido na `main` e na branch

- Com `clube=1` antes de `clube=21` na tela, a `main` dá PULAR e a branch dá a certeza falsa. Nessa ordem, a branch piora.
- Com a ordem inversa, a `main` dá a mesma certeza falsa em todos os quadros, e também a segura. A branch dá o mesmo na
  tela. A troca é de qual ordem erra, não um tipo novo de erro.
- A resposta aceita usa a leitura de maior confiança do quadro aceito. Os AC continuam provados.
- A diferença não precisa ser pequena: 0,60 e 0,55 nos quadros iniciais, 0,51 e 0,95 depois, dá o mesmo resultado.
- A correção muda `Firme`, que a spec deixava fora. O dono aprovou a emenda e o risco de a resposta oscilar com duas
  confianças quase iguais.

## Review do fix 1

`code-review high 365dfe3..HEAD`, em 27ab6f3. Quatro achados, todos reproduzidos com leituras montadas à mão.

| # | Severidade | Local | Achado | Decisão |
| --- | --- | --- | --- | --- |
| 4 | important | `Firme.trocou` | Depois de um pulo, uma dica nova que perde para outra leitura do mesmo campo não reabre a resposta. A da carta anterior fica. A `main` reabre. | fix 2: revert origin/main, task 003 |
| 5 | important | `Firme.trocou` | A resposta não reabre quando a nova leitura usada traz o valor antigo como alternativa. Quebra o AC-006. | fix 2, task 003 |
| 6 | important | `Firme.dicas` | Com duas confianças quase iguais que se alternam, nenhuma resposta sai. A `main` responde. | fix 2: revert origin/main, task 003 |
| 7 | pre_existing | `Firme` | A leitura usada, errada, some da tela e fica só a outra: a resposta fica. A `main` faz o mesmo, e o AC-007 pede isso para a animação de saída. | PR, sem fix |

## Review do fix 2

`code-review high 2078c64..HEAD`, em 63b4cc2. Cinco achados, reproduzidos na `main` e na branch com leituras montadas à
mão. O teto de dois fixes foi atingido e nenhum é Critical: nada grava nem expõe dado. Todos vão para o body do PR.

| # | Severidade | Local | Achado | `main` | Decisão |
| --- | --- | --- | --- | --- | --- |
| 8 | important | `Firme.ler` | Um campo repetido, com a leitura fraca que some e volta ou troca de valor a cada quadro: nenhuma resposta sai enquanto isso dura. | responde | PR, teto; a branch piora |
| 9 | important | `Firme.ler` | Leitura usada em dúvida (18/215) que volta invertida (215/18) e perde para outra: a resposta fica. Falha do AC-006 neste caso. | igual | PR, teto |
| 10 | important | `Firme.ler` | Uma leitura fraca nova de um campo já lido limpa a resposta certa. Ela volta igual, depois do prazo. | limpa também, por menos tempo | PR, teto |
| 11 | nit | `Firme.ler` | Duas leituras com a mesma dúvida em ordem inversa trocam de lugar: a resposta some e volta igual. | não some | PR, teto |
| 7 | pre_existing | `Firme.ler` | O mesmo achado 7, visto de novo. | igual | PR, sem fix |
