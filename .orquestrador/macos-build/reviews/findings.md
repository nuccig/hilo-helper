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
