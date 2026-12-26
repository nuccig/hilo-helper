---
id: 006
title: Demonstração e o teste de ponta a ponta
status: pending
depends_on: [005]
covers: [AC-020, AC-032]
ears_pattern: WHEN/THEN
created: 2026-12-25
---

# Task 006 — Demonstração e o teste de ponta a ponta

## Goal

As três rodadas inventadas passam pela captura de verdade e dão Higher, Lower e Skip.

## File scope (disjoint)

- `android/app/src/main/kotlin/Demo.kt`, `MainActivity.kt` (só ligar "Demo"), `AndroidManifest.xml`
- `android/app/src/androidTest/kotlin/DemoTest.kt`
- `CapturaService.kt` (só o passo 7), `android/app/src/main/res/drawable/aviso.xml`, `CapturaTest.kt`
- `Motor.kt` e `MotorTest.kt` (só o passo 8)
- `README.md` (seção Android), `.github/workflows/android.yml` (só se o teste precisar)

## Governing skill

Nenhuma.

## Steps

1. **Rodadas.** Porte de `PEDIDOS` e `rodadas` (`hol/demo.py`), com a base instalada.
2. **Desenho.** Em Compose. A composição de `tela-demo-en.png`: cartão de explicação em cima, carta no meio, dicas à direita, pergunta e botões, painel embaixo. A carta segue `desenhar` do PC: nota e posição no alto à esquerda, nome, linha PAC SHO PAS DRI DEF PHY e os números embaixo. Alargue a carta até o leitor ler a linha. Escudos e bandeiras vêm da base instalada.
   LOWER e HIGHER são desenho, sem ação.
3. **Navegação.** Voltar, avançar, concluir e fechar, com `demo.*`. Fechar encerra a captura que a demonstração ligou. Se a leitura já estava ligada, ela continua.
4. **Captura.** Abre por `PedirCaptura`. Recusa: volta ao menu.
5. **`DemoTest`.** Dá as permissões por comando, abre a demonstração, espera cada resposta com prazo folgado e compara com ACIMA, ABAIXO e PULAR. Confere que a resposta anterior sai antes da nova. Repita uma rodada com o texto em russo, o mais longo.
6. **README.** O que o app faz hoje e como rodar no emulador, em inglês, no tom do arquivo.
7. **Sobras da task 004**, em `CapturaService.kt`:
   - não converta de novo um quadro com a mesma hora do último, antes de `relerEm`: hoje a tela parada custa uma conversão a cada 80 ms;
   - com a tela apagada (`PowerManager.isInteractive`), não leia;
   - ícone da notificação: a seta dupla do app, em vetor de uma cor;
   - teste: girar, voltar, e a leitura dá uma resposta nova depois (AC-015).
8. **Campo repetido** (PR #39, já na base). Em `Motor.kt`, a `ordemDescarte` vale sem repetição, na primeira posição, como em `hol/motor.py`. Teste: o mesmo caso novo de `testar_leitura` (`clube, liga, clube, nacao`).

## Acceptance check

- [ ] `DemoTest` verde três vezes seguidas no AVD `hilo`.
- [ ] Teste negativo: com a área do painel sem apagar, ou com um veredito trocado, algum teste fica vermelho. Desfaça.
- [ ] A suíte inteira verde: `connectedDebugAndroidTest`, com a contagem.
- [ ] Capturas das três rodadas, fora do repositório.

## Context

- `CONTEXTO.md` desta run. O CI usa a imagem `google_apis` API 35: nada de Play Store nem do jogo.
- O texto da explicação cita PAC e PHY e fica dentro do quadro. Se ele atrapalhar a leitura, apague a área dele, como a do painel.
