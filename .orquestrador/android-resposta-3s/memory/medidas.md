# Medidas

Emulador `hilo`, Android 15, x86_64, 4 núcleos. Build debug com `isDebuggable = false`, só x86_64, sem commit. 3 repetições.

## Antes (`0c8c69b`)

```
1a leitura (fria): OCR               n=   3 min     672 mediana     679 max    1193
1a leitura (fria): analisar          n=   3 min    1406 mediana    1407 max    1736
1a leitura (fria): dicas na thread   n=   3 min     909 mediana     960 max    1117
BancoDicas max por dica              n=   3 min     489 mediana     504 max     515
BancoDicas mediana por dica          n=   3 min     409 mediana     411 max     430
OcrTest sozinho                      n=  15 min     356 mediana     433 max     484
carga ms                             n=   3 min     232 mediana     242 max     242
demais leituras: OCR                 n=  12 min     648 mediana     738 max    1023
demais leituras: analisar            n=  12 min    1193 mediana    1328 max    1557
demais leituras: dicas na thread     n=  12 min    1178 mediana    1306 max    1531
java MB                              n=   3 min      27 mediana      27 max      27
nativa MB                            n=   3 min      24 mediana      24 max      24
rodada cpu-escalar                   n=  30 min     276 mediana     486 max    1678
rodada cpu-nota                      n=  30 min     366 mediana     490 max     947
rodada fina                          n=  30 min     167 mediana     250 max     673
rodada triagem                       n=  30 min     135 mediana     328 max     717
sozinho cpu-escalar                  n= 192 min     272 mediana     432 max     689
sozinho cpu-nota                     n= 192 min     311 mediana     393 max     539
sozinho fina                         n= 192 min     169 mediana     222 max     307
sozinho triagem                      n= 192 min     135 mediana     206 max     275
```

## Depois da task 002 (média das execuções do agente, código entregue)

Ver a tabela do Report no PR. Impressões digitais: 74 de 74 iguais (`424512e5`).

## No jogo, antes (task 001 + reconhecimento antigo)

```
run-antes n 16 runs ['1']
  total     mediana  3979.0 p90   5711 max   6371 min 3041
  leituras  mediana     1.0 p90      2 max      2 min 1
  ocr       mediana  2235.0 p90   2571 max   2603 min 1483
  dicas     mediana  1647.5 p90   1940 max   2066 min 26
  painel    mediana     0.0 p90      0 max      0 min 0
  >3s 16
  leituras 1 n 11 mediana 3833 max 4302
  leituras 2 n 5 mediana 5238 max 6371
```
A run chegou a 16 acertos e acabou no tempo do jogo.

## Task 003 — triagem nativa (não entrou)

Medianas em ms, mesma sessão, 3 repetições. Regra: triagem na leitura cai 20% ou mais, e `analisar` não piora.

| | 002 (1ª medida) | gemm | 002 (2ª medida) | matchTemplate |
| --- | --- | --- | --- | --- |
| triagem na leitura | 301 | 289 | 331 | 391 |
| triagem sozinha | 113 | 128 | 103 | 445 |
| nota fina na leitura | 216 | 219 | 210 | 257 |
| `analisar`, 1ª leitura | 1354 | 1339 | 1336 | 1579 |
| `analisar`, demais | 1155 | 1292 | 1164 | 1416 |

Bits das notas finais: gemm 0 de 74 mudam; matchTemplate 11 de 74. O primeiro colocado nunca muda.

## No jogo, depois (código da task 002)

A run completa teve 82 acertos (recorde anterior da conta: 49). `run-82`: só ela. `run-depois`: com as outras runs do mesmo build. A regra do início do tempo é a de antes do fix do review, igual nos dois lados.

```
run-82.txt n 91 runs []
  total     mediana    3457 p90   4169 max   6804 min 2369
  leituras  mediana       1 p90      2 max      3 min 1
  ocr       mediana    2017 p90   2439 max   3165 min 1017
  dicas     mediana    1322 p90   1752 max   2574 min 18
  painel    mediana       0 p90      0 max      0 min 0
  >3s 80
  leituras 1 n 81 mediana 3382 max 4397
  leituras 2 n 8 mediana 5172.5 max 5991
  leituras 3 n 2 mediana 5169.0 max 6804
run-depois.txt n 118 runs ['14', '82']
  total     mediana  3420.5 p90   4389 max   6804 min 2369
  leituras  mediana     1.0 p90      2 max      3 min 1
  ocr       mediana  2008.5 p90   2448 max   3165 min 955
  dicas     mediana  1246.5 p90   1737 max   2574 min 18
  painel    mediana     0.0 p90      0 max      1 min 0
  >3s 103
  leituras 1 n 104 mediana 3364.0 max 4397
  leituras 2 n 11 mediana 5138 max 6048
  leituras 3 n 3 mediana 3534 max 6804
```

## No jogo, com o fix 1 do review (`954b9b2`)

Runs novas, 8 min; a última estava em 34 acertos quando parei. Conta com a regra corrigida, que mede um pouco a mais. O fix 2 tirou depois a parte do achado 1 (leitura que falha no meio da rodada); o código final não foi medido de novo no jogo.

```
  total     mediana    3487 p90   4210 max   5160 min 2433
  leituras  mediana       1 p90      2 max      3 min 1
  ocr       mediana    1877 p90   2379 max   3230 min 998
  dicas     mediana     799 p90   1661 max   2150 min 23
  painel    mediana       0 p90      0 max      0 min 0
  >3s 39
  leituras 1 n 37 mediana 3450 max 4540
  leituras 2 n 4 mediana 4840.0 max 5160
  leituras 3 n 2 mediana 3136.0 max 3189
```

## OCR (pedido do dono depois da run)

Threads do ONNX sem giro, texto guardado por recorte idêntico, quadro idêntico não relido, preparo por tabela. Mesmo emulador, build não depurável, no jogo:

| | Antes, run de 82 (n 91) | Antes, no dia da troca (n 7) | Depois (n 33) |
| --- | --- | --- | --- |
| mediana | 3457 | 3680 | 2306 |
| p90 | 4169 | 3739 | 2949 |
| pior | 6804 | 3739 | 3706 |
| acima de 3 s | 80 | 7 | 2 |
| OCR, mediana | 2017 | 2049 | 989 |

Nas lentas, a primeira leitura pegou a animação das dicas e a resposta precisou de outra leitura.
59 quadros reais, 1336 linhas, no PC: reaproveitar muda o texto de 19 (10 são o relógio do celular; o resto, espaços e quadros em animação).
Descartado: detecção menor (640, 576, 480) muda os textos; reconhecer em lotes de largura parecida corta metade do custo e lê os mesmos textos, mas a confiança passa da tolerância de 0,02 (até 0,089).

Código final, depois da revisão (só guarda linha com confiança de 0,9 ou mais), n 45: mediana 2103, p90 2948, pior 3706, 3 acima de 3 s, OCR mediana 1062. A pior foi a primeira resposta da sessão, com a memória vazia.

## A leitura espera a tela parar (pedido do dono, código final `75a2bfa`)

A pergunta aparece e a aba das dicas entra deslizando por uns 300 ms. A leitura que começava no meio disso não achava dica e se perdia. Mesmo emulador, build não depurável, no jogo. Amostras: jogando para acertar (uma sequência passou de 34) e 3 rodadas curtas errando de propósito, para medir a primeira pergunta de cada partida.

O log do app conta desde a última vez em que a tela foi vista igual: pode mostrar até uns 600 ms a mais; a menos, o máximo visto foi 83 ms. Nas 110 respostas: mediana 1825, p90 2483, pior 3253, 1 acima de 3 s. "Real" vem de uma sonda local por quadro, sem commit: do primeiro quadro que mexe até a resposta (n 58, pior 2388 ms).
