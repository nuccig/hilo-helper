# Findings — motor-campo-repetido

`code-review high origin/main...HEAD`. Dois achados, os dois anteriores a este PR. Nenhum passa na régua do fix: nenhum
AC pede a correção, e a spec deixa `hol/app.py` fora.

| # | Severidade | Local | Achado | Decisão |
| --- | --- | --- | --- | --- |
| 1 | pre_existing | `hol/app.py:139` | Duas dicas lidas como o mesmo campo, com valores diferentes: vale a última da tela, mesmo com confiança menor, sem aviso. O review reproduziu uma certeza falsa: `clube=21` (0,95) e `clube=1` (0,51) dão ABAIXO com `certeza=True` pelo `clube=1`. | PR; merece issue própria |
| 2 | pre_existing | `hol/app.py:140` | O campo repetido fica na posição da leitura menos confiável, mesmo quando vale a mais confiável. Uma dica boa pode sair antes de uma mal lida. O veredito continua PULAR. Achado por leitura do código. | PR; mesma causa do 1 |
