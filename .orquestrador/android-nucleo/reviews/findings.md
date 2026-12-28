# Findings — code-review xhigh, origin/fase/27-android...749cfbb

Régua: entra no fix só o que quebra um AC, grava dado errado, regride contra a main ou expõe dado.
O review não achou resultado errado no porte. Nada no app chama a biblioteca ainda.

| # | Sev. | Local | Finding | Decisão |
| --- | --- | --- | --- | --- |
| 1 | important | Leitor.kt:96 | `recarregar` fecha o banco antigo antes de criar o novo; se a carga falha, o leitor fica inutilizado | PR body, #22 |
| 2 | important | Leitor.kt:243 | `close`/`recarregar` durante `ler` liberam memória nativa em uso | PR body, #22 |
| 3 | important | Leitor.kt:238 | interrupção da thread solta o quadro cedo e perde a flag | PR body, #22 |
| 4 | important | Ajudante.kt:26 | construtor que falha vaza as sessões do OCR | PR body, #22 |
| 5 | important | BancoDicas.kt:93 | PNG de 16 bits derruba a carga; as imagens atuais são de 8 bits | PR body |
| 6 | pre_existing | hol/motor.py:143 | campo repetido em `ordem_descarte` dá KeyError no PC | PR body |
| 7 | nit | Motor.kt:135 | no mesmo caso, o Kotlin repete o campo em `ignoradas` | PR body, junto com o 6 |
| 8 | nit | Leitor.kt:190 | quadro de 4 canais não é recusado | PR body, #22 |
| 9 | nit | LeitorTest.kt:81 | contagens 39 e 16 fixas: recorte novo deixa o job vermelho | PR body |
| 10 | nit | MotorTest.kt:26 | padrões de largura, nota e threads não são comparados com config.json | PR body |
| 11 | nit | preparar.py:187 | `_pergunta`, `_valores`, `_cabecalho` só cobertos por 5 telas | PR body |
| 12 | nit | Ocr.kt:354 | fechar duas vezes lança exceção | PR body, #22 |
| 13 | nit | README.md:116 | a prévia do site ficou dentro da seção Android | **fix**: regride o README da main |
| 14 | nit | preparar.py:44 | `imwrite` dentro de `assert` some com `python -O` | PR body |
| 15 | nit | BancoDicasTest.kt:25 | o teste não fecha o banco | PR body |

# Findings — code-review high, 749cfbb..HEAD (o fix)

| # | Sev. | Local | Finding | Decisão |
| --- | --- | --- | --- | --- |
| 16 | pre_existing | hol/motor.py:143 | o mesmo do 6 | PR body |
| 17 | nit | README.md:115 | os dois `cd android &&` colados num só shell: o segundo falha | PR body; cada linha funciona da raiz, como o texto diz |
| 18 | nit | findings.md | a issue #22 não cita os itens adiados | PR body os lista; levar para a #22 na `/fechar-rodada` |
| 19 | nit | verify-001.log | faltava a prova de valor alterado | feita, verify-002.log |
