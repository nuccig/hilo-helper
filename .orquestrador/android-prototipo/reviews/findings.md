# Findings — android-prototipo

Review 1: `code-review xhigh origin/fase/27-android...HEAD` em f1d20bc. 15 achados.

| # | Sev. | Local | Achado | Decisão | Status |
| --- | --- | --- | --- | --- | --- |
| 1 | important | `painel.js:85` | O alvo X fica embaixo da posição inicial. Um arraste curto solta o painel no X e para a leitura. | `fix`: quebra AC-010. O X só vale depois que o dedo saiu do raio dele uma vez. Acrescente um arraste curto a `gestos()`. | resolved |
| 2 | important | `capturar.mjs:248` | A 360 dp a faixa livre escalada tem 131 dp e o cartão tem 134 a 138. O script não mede. | `fix`: quebra AC-008. Meça a faixa nas duas larguras, com topo e base na escala da largura. Em tela estreita, reduza os espaços do cartão até caber, com folga de pelo menos 1 dp. A 412 dp nada muda. | resolved |
| 3 | important | `painel.js:74` | O ponto estacionado na lateral volta para o meio depois de abrir e encolher. | `fix`: quebra AC-010, o arraste se desfaz. Guarde a posição escolhida separada da posição ajustada à tela. Acrescente o caso a `gestos()`. | resolved |
| 4 | nit | `telas.js:35` | A primeira tela não tem botão para seguir ao menu. | body do PR | open |
| 5 | nit | `base.css:9` | O russo é medido em Segoe UI, que o Android não tem. | body do PR | open |
| 6 | nit | `capturar.mjs:136` | A busca por palavras de PC perde a palavra no fim de um título. | body do PR | open |
| 7 | nit | `capturar.mjs:38` | Se o Chrome trava, o script só diz "timeout". | body do PR | open |
| 8 | nit | `capturar.mjs:14` | `--quebrar zona`, sem o sinal de igual, vira execução normal. | body do PR | open |
| 9 | nit | `painel.js:57` | "Your stats" e "Start again" do painel não reagem ao toque. | body do PR | open |
| 10 | nit | `index.html:41` | Redimensionar o navegador recomeça a tela. | body do PR | open |
| 11 | nit | `textos-novos.md:23` | Faltam os textos da notificação da captura. | body do PR | open |
| 12 | nit | `capturar.mjs:109` | A medida de contraste não vê opacidade acima do primeiro fundo opaco. | body do PR | open |
| 13 | nit | `capturar.mjs:132` | A área de toque dos botões do cartão não é medida. | body do PR | open |
| 14 | nit | `painel.js:89` | Botão direito e segundo dedo contam como toque. | body do PR | open |
| 15 | nit | `telas.js:148` | O foco do teclado se perde a cada passo da demo. | body do PR | open |

Review 2: `code-review high 4b3ee9e..HEAD` em 9b3577a. 5 achados.

| # | Sev. | Local | Achado | Decisão | Status |
| --- | --- | --- | --- | --- | --- |
| 16 | important | `painel.js:105` | Um arraste curto que começa no topo ou na lateral do cartão ainda para a leitura. | `fix: revert 4b3ee9e` só da lógica `saiu` em `painel.js`. O achado 1 reabre e a causa raiz é a posição do X: em `base.css`, suba o `.alvo` até o centro ficar em 655 dp na tela de 914 dp, na escala `--j`. O raio de 56 dp deixa de tocar qualquer ponto do cartão inicial. Teste em `gestos()`: arraste curto a partir do centro, do topo e das laterais. | resolved |
| 17 | important | `painel.js:110` | Devolver o painel ao lugar inicial para a leitura. | `fix`: mesma causa do 16. Teste: subir 100 dp, voltar ao início e soltar mantém o painel. | resolved |
| 18 | important | `painel.js:84` | O ponto estacionado perde a lateral se a pessoa move o cartão aberto antes de encolher. | body do PR: a posição final é da #22 | open |
| 19 | nit | `painel.js:106` | Da posição inicial, arrastar direto para o X não faz nada. | `fix`: mesma causa do 16. Teste: arrastar direto do início até o X remove o painel. | resolved |
| 20 | nit | `capturar.mjs:209` | Se o toque deixa de encolher, o script mostra um TypeError em vez do gesto que falhou. | body do PR | open |

Review 3: `code-review high 7531a7a..HEAD` em e9fd0b9. 5 achados. O teto de dois fixes foi atingido: todos vão para o body do PR.

| # | Sev. | Local | Achado | Decisão | Status |
| --- | --- | --- | --- | --- | --- |
| 21 | important | `base.css:103` | A 360 dp, um arraste de 30 dp para cima, a partir do topo do cartão, ainda para a leitura. | body do PR | open |
| 22 | important | `base.css:103` | Subir o painel pelo centro entre 104 e 216 dp solta em cima do X e para a leitura. | body do PR, com pergunta de layout ao dono | open |
| 23 | important | `painel.js:109` | Com o painel já em cima da área do X, um arraste curto pelo meio para a leitura. | body do PR | open |
| 24 | nit | `capturar.mjs:210` | Os gestos não são testados a 360 dp. | body do PR | open |
| 25 | nit | `capturar.mjs:202` | O teste de soltar no X passa mesmo com o X escondido; outra medida pega o caso. | body do PR | open |

Desvio da spec: D2 e AC-009 dizem que o X aparece "embaixo". Ele fica a 72% da altura da tela, acima do painel inicial. O dono decide no PR.
