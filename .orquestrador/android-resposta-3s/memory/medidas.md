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
