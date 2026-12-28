---
title: Plano — android-instalador-download
status: approved
---

# Plano

Sem dependência nova. O repositório não tem `docs/adr`.

## Desenho

1. **`Programa` guarda o APK pronto.** `MainActivity` diz quando o menu está na frente: `Programa.naFrente(instalar)` em `onResume`, `Programa.naFrente(null)` em `onPause`. O download, ao terminar, guarda o arquivo. O instalador abre quando há arquivo guardado e menu na frente, e o arquivo sai da espera. Tudo sob a trava de `Programa`: o menu não sai da frente no meio da abertura. `tocar` deixa de receber `instalar`.
2. **`BaixarService`**, serviço em primeiro plano do tipo `dataSync`. Ele só mostra a notificação e mantém a rede: a thread do download continua em `Programa`. Começa no toque, com o app na tela, e para no fim do download.
3. **`startService`, não `startForegroundService`**, como em `CapturaService.iniciar`: um download que acaba logo não derruba o app.
4. **Negado ou no limite de 6 h por dia:** o serviço para e o download segue sem ele.
5. **Notificação:** canal novo, sem som, id 2. O título é `android.baixando_versao`, que já existe. Sem porcentagem nem botão de cancelar: a porcentagem está no menu.
6. **Frase nova:** `android.baixar.canal`, o nome do canal nas configurações do Android.

## Trade-offs

D1 — como não perder o download:

| Opção | Consequência |
| --- | --- |
| **A. Serviço em primeiro plano** (escolhida pelo dono) | O download termina com o app fora da tela. Traz uma permissão que o Android não pergunta à pessoa, uma notificação e uma frase. Queda de internet ainda recomeça do zero |
| B. Guardar o pedaço e continuar na volta | Sem notificação nem permissão. O download não anda enquanto a pessoa joga: ela volta e ainda espera |
| C. `DownloadManager` do Android | Continua fora da tela e depois de queda da internet. O arquivo sai do cache privado, o progresso passa a ser consultado, e a conferência de HTTPS no redirecionamento deixa de ser nossa. Mudança maior |

## Tasks

Uma task, 001, cobre AC-001 a AC-009. As duas correções mudam as mesmas funções de `Programa.kt`: não há corte em paralelo.

## Riscos

- Fabricante que mata serviços em primeiro plano: só um celular de verdade mostra.
- Android 11 a 14: o AVD disponível é Android 15.
