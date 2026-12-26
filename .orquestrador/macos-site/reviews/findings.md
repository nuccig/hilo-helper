# Findings — macos-site

## Rodada 1: `code-review xhigh origin/fase/26-macos...f7f1a06`

"Entra" = quebra um AC, grava dado errado, regride ou expõe acesso (régua do orquestrador). O resto vai para o body do PR.

| # | Severidade | Local | Achado | Decisão |
| --- | --- | --- | --- | --- |
| 1 | important | `build.yml` passo que grava | Rascunho que ganha ou perde o zip num novo intento: o parágrafo do topo fica falso. | PR: o AC-010 manda não mudar as notas de um rascunho que existe |
| 2 | important | `site/app.js` | O endereço `/#mac` rola antes de os textos entrarem. Medido no Chromium: para 617 px antes do bloco em 1280 px, e 1531 px antes em 375 px. | fix (AC-009: o link das notas leva ao bloco de Mac) |
| 3 | important | `novidades.130.mac` | No Windows, a janela de novidades abre só com a linha de Mac. | PR: é o T3, aprovado pelo dono |
| 4 | nit | `mac.mais.texto`, README | Não diz para fechar o app antes de trocar, nem que o macOS pode bloquear cada versão nova. | PR |
| 5 | nit | `mac.4.android`, README | Não diz "instale" o scrcpy; só o link explica. | PR |
| 6 | nit | `site/app.js` | O botão dá 404 quando o último release não tem o zip. | PR: é o D2, aprovado pelo dono |
| 7 | nit | `site/index.html` | Quem baixa pela linha do macOS vê primeiro os passos do Windows, sem título que diga isso. | PR |
| 8 | nit | `faq.*`, `bug.texto` | As perguntas só respondem para Windows. | PR: fora do escopo da spec |
| 9 | nit | `hol/testes.py` | O teste de nomes não cobre "New version", a frase das novidades nem os textos em inglês do README e do `build.yml`. | PR |
| 10 | nit | `site/index.html` | Dois botões "Download" iguais para leitor de tela. | PR |

Fix da rodada 1: a linha 2, em `ff73fda`.

## Rodada 2: `code-review high f7f1a06..0f51e77`

| # | Severidade | Local | Achado | Decisão |
| --- | --- | --- | --- | --- |
| 11 | important | `site/app.js` | A rolagem espera as fontes: numa conexão lenta, a página puxa de volta quem já começou a ler. | fix: tirar a espera das fontes, que entrou em `ff73fda` |
| 12 | nit | `site/app.js` | Até as fontes chegarem, a página mostra o lugar errado. | resolvido pelo mesmo revert |
| 13 | nit | `site/app.js` | Recarregar um endereço com âncora volta ao começo da seção (segunda metade do achado 11). | PR |
| 14 | pre_existing | `site/app.js` | Se o arquivo de idioma não carrega, a página aparece sem texto. | PR |

Fix da rodada 2: a linha 11, em `fa6ed59`. A linha 12 sai junto.

## Rodada 3: `code-review high 0f51e77..fa6ed59`

Dois fixes é o teto, e nenhum achado é Critical. As linhas 13 e 14 apareceram de novo, sem mudança.

| # | Severidade | Local | Achado | Decisão |
| --- | --- | --- | --- | --- |
| 15 | important | `site/app.js` | A fonte que chega depois da rolagem muda a altura do que está acima. Medido em 24 leituras: até 95 px de desvio, com o bloco ainda na tela. | PR |
