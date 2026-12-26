---
id: 004
title: Serviço de captura, laço de leitura e a espera
status: pending
depends_on: [003]
covers: [AC-011, AC-012, AC-013, AC-014, AC-015, AC-016, AC-017, AC-018, AC-019, AC-021, AC-026]
ears_pattern: WHEN/THEN
created: 2026-12-25
---

# Task 004 — Serviço de captura, laço de leitura e a espera

## Goal

O app captura a tela, lê e entrega cada conclusão ao painel, sem gravar nada, e para limpo em todos os casos.

## File scope (disjoint)

- `android/app/src/main/kotlin/`: `Quadro.kt`, `Firme.kt`, `PedirCaptura.kt`, `CapturaService.kt`, `Painel.kt` (provisório)
- `MainActivity.kt` (só ligar "Start reading"), `AndroidManifest.xml`
- `android/app/src/androidTest/kotlin/`: `QuadroTest.kt`, `FirmeTest.kt`, `CapturaTest.kt`

## Governing skill

Nenhuma.

## Steps

1. **Meça antes de construir** e escreva no Report:
   - `appops set io.github.nuccig.hilohelper PROJECT_MEDIA allow` dispensa o pedido no Android 15? E `SYSTEM_ALERT_WINDOW allow`?
   - com `createConfigForDefaultDisplay`, o pedido ainda oferece "um app só"?
   - depois do `onStop`, o serviço e a janela do painel continuam vivos? Precisa mudar o tipo do serviço?
2. **`Quadro.kt`.** `Image` RGBA para `Mat` BGR de 3 canais, respeitando `rowStride` e `pixelStride`. `apagar(mat, retangulos)` como `captura._apagar`: corta na borda da imagem.
3. **`Firme.kt`.** Porte de `Firme` (`hol/app.py`), com `paradas`, `reler` e `dicas`.
4. **`PedirCaptura.kt`.** Tela transparente que pede a captura e liga o serviço. No Android 14+, `createConfigForDefaultDisplay()`. Recusa: fecha, sem serviço. Toque duplo não abre dois pedidos. Serve ao menu, ao "Start again" e à demonstração.
5. **`CapturaService.kt`.** Serviço em primeiro plano `mediaProjection`. Ordem do Android 14+: `startForeground`, `getMediaProjection`, `registerCallback`, um só `createVirtualDisplay`. Trate falha em cada passo: solte tudo e não derrube o app.
   - A notificação usa `android.servico.*` e tem a ação Parar.
   - Carregue o `Ajudante` na thread de leitura, com `carregando` no painel. Falha: `erro_carregar`.
   - O laço é o de `Laco.run`: miniatura 96x192 em cinza, limite 1,2, `reler_em`, `lendo_dicas`, `erro_leitura`. Sem quadro novo quer dizer tela igual: guarde o último em memória.
   - A resposta velha sai do painel antes da nova: `Firme` devolve nulo, e o painel mostra `lendo_dicas`.
   - Mudou o painel: grave a hora, descarte quadros até ela mais uma folga, e peça um redesenho depois da folga. Compare com o relógio do `Image.timestamp`; meça qual é.
   - Enquanto a pessoa arrasta, não leia.
   - Rotação: um só `redimensionar`, chamado por `onCapturedContentResize` (API 34) e por `onConfigurationChanged` antes dela. Troque o `ImageReader` e solte o antigo sem corrida com a leitura.
   - Pare no X, na notificação ou no `onStop`. O fim não espera a leitura na thread principal. Solte `VirtualDisplay`, `ImageReader`, `MediaProjection`, `Ajudante` e os `Mat`.
   - `onStop` do Android: painel em `parou`, sem captura e sem `Ajudante`. "Start again" chama `PedirCaptura`.
6. **`Painel.kt` provisório.** Janela `TYPE_APPLICATION_OVERLAY`, sem foco, que mostra o estado em texto. É uma `ComposeView`. Fora de uma `Activity`, ponha na view `setViewTreeLifecycleOwner` e `setViewTreeSavedStateRegistryOwner` com um dono próprio, em `RESUMED` enquanto a janela existe e `DESTROYED` ao fechar. O estado muda só na thread principal. Deixe pronto o contrato para a task 005: `mostrar(conselho)`, `estado(codigo)`, `parou()`, `retangulos()`, `aoMudar`, `aoFechar`, `aoRecomecar`, `fechar()`.
7. **Contagem para teste.** O serviço expõe o último resultado mostrado, para o teste de ponta a ponta. Não escreva dica nem quadro no log; veredito e estado podem.

## Acceptance check

- [ ] `FirmeTest`: todas as sequências de `testar_firme` (`hol/testes.py`), com as mesmas respostas. Conte as asserções do PC e as suas.
- [ ] `QuadroTest`: imagem com `rowStride` maior que a largura; canais na ordem BGR; retângulo que sai da borda; retângulo vazio.
- [ ] `CapturaTest`: ligar, ler um quadro da nossa tela com cor conhecida, área do painel preta, parar, e nada sobra (serviço, janela, notificação). Abrir e fechar o painel cinco vezes não vaza janela nem composição.
- [ ] Roteiro por `adb` com o pedido de verdade: aceitar, recusar, parar pela notificação, bloquear a tela, "Start again", girar e voltar.
- [ ] Tocar fora do painel chega ao app de baixo. Use uma tela nossa.
- [ ] Lista de `/data/data/io.github.nuccig.hilohelper` antes e depois de uma sessão: nenhum arquivo novo de imagem. `run-as` serve.

## Context

- `CONTEXTO.md` desta run e o serviço da #19: `git show origin/spike28:android-spike/app/src/main/kotlin/CapturaService.kt`. Ele provou captura e painel no jogo. Falhas conhecidas dele: quadro velho depois de mover o painel, nenhuma rotação antes da API 34, `createVirtualDisplay` nulo.
- O painel e o quadro usam os mesmos pixels: tela inteira por `maximumWindowMetrics`, janela com `FLAG_LAYOUT_IN_SCREEN` e `fitInsetsTypes = 0`.
- Uma leitura leva 1,5 a 1,9 s no emulador.
- A task 001 deixou o leitor seguro para `close` durante `ler`: o `close` espera.
