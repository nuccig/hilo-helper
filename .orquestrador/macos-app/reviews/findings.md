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
| 6 | important | `hol/captura.py` `_achar` | Título parecido ganha do programa: com o celular minimizado, a página da Apple no navegador vira o celular. | fix (AC-004) |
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
