# Findings — macos-app

## Rodada 1: `code-review xhigh origin/fase/26-macos...a66dfb1` + olhada do controller nas capturas

"Entra" = quebra um AC desta run (régua do orquestrador). O resto vai para o body do PR.

| # | Severidade | Local | Achado | Decisão |
| --- | --- | --- | --- | --- |
| 1 | important | `hol/captura.py` `_achar` | Várias janelas com o mesmo título: vale a primeira, que pode ser a auxiliar pequena do iPhone Mirroring. O guia guarda só o título. | fix (AC-004) |
| 2 | important | `hol/captura.py` `_foto_mac` | A barra de título deixa `img.max()` acima de 24: conteúdo preto passa por foto boa e a foto da tela nunca roda. | fix (AC-006) |
| 3 | important | `hol/captura.py` `_foto_mac` | Barra de título somada a barras pretas laterais: `area_util` não recorta o celular. Só com a janela mais larga que o celular. | PR |
| 4 | important | `hol/tutorial.py` `_alvo` | Janela minimizada: o guia diz "esperando abrir"; o painel diz "minimizada". | PR |
| 5 | important | `hol/captura.py` `_esperar` | ScreenCaptureKit travado: o guia segura a janelinha por até 12 s. | PR |
| 6 | important | `hol/captura.py` `_achar` | Título parecido ganha do programa: com o celular minimizado, a página da Apple no navegador vira o celular. | fix em `41e2cc1`, reaberto pelo revert do 18 → PR |
| 7 | important | `hol/captura.py` `_medir_mac` | Janela escolhida à mão e minimizada sai como `sem_janela`. | PR |
| 8 | important | `hol/captura.py` `_esperar` | Recusa do ScreenCaptureKit (-3801) vira erro genérico, sem o botão da permissão. | fix (AC-007) |
| 9 | important | `hol/captura.py` `_foto_mac` | Lista guardada por número e tamanho: mudar de monitor sem redimensionar pode manter a escala antiga. | fix (AC-005) |
| 10 | important | `hol/captura.py` `_foto_mac` | Foto da tela com a janela passando da borda: área fora do monitor. Só no caminho reserva; precisa de um Mac. | PR |
| 11 | pre_existing | `hol/tutorial.py` `_olhar` | Trocar de iPhone para Android com a janela do iPhone aberta mantém o iPhone. | PR |
| 12 | pre_existing | `hol/app.py` laço | `detalhe` de um erro antigo se repete no log. | PR |
| 13 | nit | `hol/captura.py` `_achar` | Com os dois programas abertos, não usa o celular escolhido no guia. | PR |
| 14 | nit | `.gitignore` | `macos-*.png` vale para o repositório inteiro. | PR (a #18 põe imagens no site) |
| 15 | important | `hol/idiomas/de.json` `estado.sem_permissao.titulo` | Título cortado no painel ("Kein Blick auf den Bildschi"). | fix (AC-007) |
| 16 | important | `hol/idiomas/de.json` `tutorial.estado.sem_permissao` | "starte neu" não diz o que reiniciar. Há 115 px livres. | fix (AC-007) |
| 17 | nit | `hol/idiomas/ru.json` `estado.sem_permissao.ajuda` | Três linhas encostam na borda do painel. O texto `estado.sem_janela.ajuda` do Windows já faz o mesmo. | fix junto com 15 e 16 (texto novo desta run) |

Fix da rodada 1: `41e2cc1`. As linhas 1, 2, 8, 9, 15, 16 e 17 estão resolvidas, e a 6 reabriu na rodada 2; 9 sem teste, porque pede PyObjC.

## Rodada 2: `code-review high 95ced81..41e2cc1`

A 18 quebra o AC-004 e nasceu do primeiro fix: a régua manda reverter o trecho. As outras não quebram um AC.

| # | Severidade | Local | Achado | Decisão |
| --- | --- | --- | --- | --- |
| 18 | important | `hol/captura.py` `_achar_mac` | Um trecho de título (`--titulo Vysor`) perde para o iPhone Mirroring ou o scrcpy abertos. A escolha no guia grava o título inteiro e continua ganhando. | fix: revert a66dfb1 (ordem da busca), em `d67adc8` |
| 19 | important | `hol/captura.py` `tem_permissao` | Depois de uma recusa, o guia só sabe que a permissão voltou quando o laço tira uma foto. O texto já manda reabrir o app. | PR |
| 20 | important | `hol/captura.py` `_achar_mac` | Janela de outro programa com título idêntico e maior ganha da janela do celular. | PR |
| 21 | important | `hol/captura.py` `_preta` | Barra mais alta que 28 pontos ou borda clara ainda esconde a foto preta. Precisa de um Mac. | PR |
| 22 | pre_existing | `hol/captura.py` `_achar_mac` | Janela auxiliar com o mesmo título, e a principal minimizada: `janela_pequena` em vez de `minimizada`. | PR |
| 23 | nit | `hol/tutorial.py` `_olhar` | Na primeira recusa, a faixa mostra `sem_celular` por cerca de 1 s. | PR |

## Rodada 3: `code-review high f8621dc..d67adc8`

Dois fixes é o teto, e nenhum achado é Critical. Todos vão para o PR.

| # | Severidade | Local | Achado | Decisão |
| --- | --- | --- | --- | --- |
| 6 | important | `hol/captura.py` `_achar_mac` | Reaberto, e vale também para o título padrão: qualquer janela com "AirMirror" no título ganha do iPhone Mirroring aberto. | PR |
| 24 | important | `hol/captura.py` `_achar_mac` | Título parecido pega a primeira janela, que pode ser a auxiliar pequena. | PR |

As linhas 7 e 22 apareceram de novo, sem mudança.
