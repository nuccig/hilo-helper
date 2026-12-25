# Findings — macos-release-sem-arquivo

`code-review high origin/fase/26-macos...HEAD`. Quatro achados, nenhum passa na régua do fix.

| # | Severidade | Local | Achado | Decisão |
| --- | --- | --- | --- | --- |
| 1 | nit | `hol/rede.py:71` | Quem procura uma versão à mão no Mac lê "You have the latest version" quando a nova não tem arquivo de Mac. Nada vai para o log. | PR; aceito na spec (Consequência) |
| 2 | nit | `hol/rede.py:70` | Só o último release conta. Um release sem o arquivo esconde um anterior que o tem. | PR; fora do escopo na spec |
| 3 | nit | `hol/testes.py:214` | Nenhum teste liga `rede.ARQUIVO_MAC` ao nome no `build.yml`. Um nome trocado só lá calaria o aviso no Mac. | PR |
| 4 | pre_existing | `hol/rede.py:72` | No Mac, `url` e `sha256` são os do instalador de Windows. Sem efeito: `atualiza_sozinho` é sempre falso no Mac. | PR |
