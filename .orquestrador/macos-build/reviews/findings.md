# Findings — macos-build

## Rodada 1: `code-review xhigh origin/fase/26-macos...884fba1`

"Entra" = quebra um AC, grava dado errado, regride ou expõe acesso (régua do orquestrador). O resto vai para o body do PR.

| # | Severidade | Local | Achado | Decisão |
| --- | --- | --- | --- | --- |
| 1 | important | `build.yml` `draft-release` | O download traz o zip de um intento anterior da mesma run, mesmo com o `macos` vermelho agora. Visto na run 51730262182, intento 2. | fix (AC-006, AC-008) |
| 2 | important | `build.yml` `needs` | O rascunho espera o job de Mac, fila incluída. | PR: é o T2, aprovado pelo dono |
| 3 | important | `build.yml` passo que grava | Rascunho antigo da mesma tag, com zip antigo, e `macos` vermelho agora: o zip velho fica ao lado do instalador novo, sem aviso. | fix (AC-008, arquivo errado no release) |
| 4 | pre_existing | `hol/rede.py` `programa_novo` | Num release sem o arquivo de Mac, o app de Mac avisa de uma versão que ele não pode baixar. | PR |
| 5 | pre_existing | `hol/painel.py` `iconphoto` | O ícone de 32 px da janela pode trocar o do Dock enquanto o app roda. Conferir na foto do runner. | PR |
| 6 | nit | `assinar_mac.sh` | A assinatura com o certificado certo ainda não tinha rodado. | resolvido pelo build 3, ver `memory/verify-001.log` |
| 7 | nit | `assinar_mac.sh` | Tag sem os Secrets sai ad-hoc, e só um aviso do CI diz isso. | PR (o AC-005 pede só o aviso) |
| 8 | nit | `build.yml` passo que grava | O zip entra depois num rascunho e a linha "is missing" continua nas notas. | PR (o AC-010 manda não mudar as notas) |
| 9 | nit | `build.yml` prova | `open` descarta o stderr: um app que morre ao abrir não deixa o motivo no log. | PR |
| 10 | nit | `build.yml` prova | A prova aceita `modo tela`, o plano B da captura. | PR (os builds mostraram `modo direta`) |
| 11 | nit | `build.yml` prova | 20 s para carregar e capturar pode ser pouco num runner lento. | PR |
| 12 | nit | `build.yml` job `macos` | Teste vermelho agora esconde o resultado do pacote. | PR |
| 13 | nit | `build.yml` `draft-release` | O job tem `contents: write` também em PR do próprio repositório. PR de fork continua só com leitura. | PR: quem abre PR na branch do repositório já pode escrever nele |

Fix da rodada 1: as linhas 1 e 3, em `f946109`. O build 3 confirmou a linha 5 na foto: o Dock troca o ícone com o app aberto.

## Rodada 2: `code-review high 884fba1..affce6b`

| # | Severidade | Local | Achado | Decisão |
| --- | --- | --- | --- | --- |
| 14 | important | `build.yml` passo que grava | O fix 1 põe o aviso nas notas de um rascunho que já existe, e nada o tira quando o zip chega depois. | fix: revert 884fba1, só esse trecho. As notas de um rascunho existente não mudam; quem avisa é o `::warning::` do CI |
| 15 | pre_existing | `build.yml` | Duas runs da mesma tag, com a tag movida: a mais velha pode gravar por cima da mais nova. | PR |
| 16 | nit | `build.yml` `macos` | Se só o envio da foto falhar, o job fica vermelho e o zip bom é descartado. | PR |
| 17 | nit | `build.yml` passo que grava | Um erro da API entre enviar o instalador e apagar o zip antigo deixa os dois no rascunho. O job fica vermelho. | PR |
| 18 | nit | `findings.md` | A linha 6 cita um log que ainda não estava no commit. | resolvido: `memory/verify-001.log` entra no fim da run |

Fix da rodada 2: a linha 14, em `3bf300b`. A linha 3 fica resolvida só com o apagar do zip antigo.

## Rodada 3: `code-review high affce6b..3bf300b`

Dois fixes é o teto, e nenhum achado é Critical. As linhas 8, 15 e 17 apareceram de novo, sem mudança.

| # | Severidade | Local | Achado | Decisão |
| --- | --- | --- | --- | --- |
| 19 | important | `build.yml` passo que grava, `README.md` | Rascunho que perde o zip num novo intento: as notas não dizem, e o README promete que dizem. O job `macos` fica vermelho e o CI avisa. | PR |
| 20 | nit | `tasks/001` | O texto da task citava o aviso que o fix 2 tirou. | resolvido no fechamento da run |
