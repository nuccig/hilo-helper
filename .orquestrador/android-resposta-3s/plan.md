---
title: Plano — android-resposta-3s
status: approved
spec: spec.md
created: 2026-12-30
---

# Plano

Sem dependência nova. O repositório não tem `docs/adr`. Três tasks em série: elas dividem o emulador e o build.

## Desenho

1. **`Tempos`** (task 001), objeto do processo, como `Cartas` e `Programa`: sobrevive à sessão, some com o processo. A conta fica numa classe sem Android, testável com horas dadas. `CapturaService.ler` avisa cada leitura; `mudou` conta as mudanças do painel; o fim é marcado na thread principal, depois de `painel.mostrar`. `Firme` já decide quando a pergunta ou as dicas são novas (`desde`): a conta usa essa decisão, sem outra regra.
2. **Relato:** `Ajuda.urlIssue` junta as linhas depois de `bug.modelo`, como o PC faz com `bug.dicas`. Duas frases: um título e uma linha com `{…}`.
3. **Triagem com as mesmas contas** (task 002): janelas e normas uma vez por tamanho; vetores reusados; e o produto feito para todas as janelas de uma vez. Cada janela tem a sua soma, na mesma ordem de antes, então o resultado tem os mesmos bits. O laço de dentro vira `soma[p] += t * janela[p]`, que o ART pode vetorizar.
4. **Nota fina com as mesmas contas** (task 002): os laços por pixel sem divisão por elemento. Cache dos modelos escalados só se `escalar` ainda pesar mais de 10% da nota fina depois disso. Se entrar, tem limite de tamanho, e a medida separa a primeira leitura das seguintes.
5. **Passo 3** (task 003): medir de novo depois da 002 e decidir pelos números da leitura inteira. Triagem mais pesada: nativa. Nota fina mais pesada: menos finalistas ou menos tamanhos.

## Trade-offs

- **D1, D2:** na spec.
- **Reduzir finalistas:** os testes cobrem 48 dicas, e uma imagem de fora deles pode cair do corte sem nenhum teste ver. Por isso a task também mede em que lugar da triagem estava o pior vencedor.

## Tasks

| Task | Arquivos | ACs |
| --- | --- | --- |
| 001 | `Tempos`, `CapturaService`, `Firme`, `Ajuda`, frases, testes | 001 a 005 |
| 002 | `BancoDicas.kt`, `BancoDicasTest.kt` | 006, 007 |
| 003 | os da 002 | 008 |

AC-009 e AC-010 são do controller. A run do AC-010 roda com o build de medida, sem gastar moedas. Uma run igual com a 001 e sem a 002 dá o "antes".

## Riscos

- O emulador roda x86_64. O ganho em ARM pode ser outro: só o relato de um celular mostra.
- O ART pode não vetorizar o laço. A medida decide.
