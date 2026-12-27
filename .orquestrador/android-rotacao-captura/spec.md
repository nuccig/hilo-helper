---
title: Android — captura certa depois de girar o celular
status: approved
created: 2026-12-27
issue: 46
---

# Spec — captura certa depois de girar o celular

## Problema

Depois de girar o celular e voltar, a captura pode ficar em 45% do tamanho ou sem quadro novo. O painel não responde até a próxima rotação ou um novo início.

## Users & job to be done

Quem joga no Android (experimental): girar o celular por engano e continuar a receber respostas, sem reiniciar a captura.

## Causa medida

Emulador `hilo`, Android 15, app de `10071ce`. Os números completos ficam em `memory/verify-001.log`.

1. O Android calcula a escala a partir do tamanho da superfície do `ImageReader`. Ele só recalcula quando a tela virtual muda, não quando só a superfície muda.
2. `redimensionar` chama `resize()` e só depois troca a superfície. Se o Android recalcula entre os dois passos, ele usa a superfície velha: escala 0,45 até a próxima rotação. Esta é a falha da issue. Ao voltar para em pé, o quadro sai encolhido. Ao deitar, não chega quadro.
3. Inverter a ordem não basta. O leitor novo recebe quadros antes de `leitor = novo`. O app ignora esses quadros e não os retira da fila. Com a tela parada, não chega mais nenhum. Esta perda só foi vista com a ordem invertida e com pausa.

Sem pausa, a base errou 5 de 180 rotações na sonda, todas com a escala presa. Os dois protótipos de conserto erraram 0 de 80 cada um: sem pausa, a amostra não os separa.

Prova por pausa de 200 ms no meio da troca:

| Variante | Rotações certas |
| --- | --- |
| ordem atual | 0 de 10 |
| só a superfície antes do `resize` | 1 de 40 |
| só o leitor publicado antes | 0 de 6 |
| as duas mudanças | 40 de 40 |

A causa é do app. O log do Android só mostra a consequência.

## Escopo

**Dentro:** `CapturaService.redimensionar`; a prova por repetição no emulador, antes e depois.

**Fora:**
- `Ajudante.kt` e `Firme.kt` (#47); `Programa.kt` (#49).
- Mudar, pular ou repetir `DemoTest.girarEVoltarDaUmaRespostaNova`, ou qualquer prazo dele.
- Textos, visual, versão, tag e release.
- `parar_no_meio_do_carregamento_nao_derruba` (achado 18 do #40).

## Critérios de aceite

- [x] **AC-001** — **WHEN** a tela gira, em qualquer sentido, **THEN** a última escala que o Android aplica à captura é 1,0 e chega um quadro do tamanho novo.
- [x] **AC-002** — **WHERE** há uma pausa de 200 ms entre os dois passos da troca (só no experimento) **WHEN** a tela gira 40 vezes **THEN** as 40 rotações dão um quadro certo.
- [x] **AC-003** — **GIVEN** a demonstração com resposta na tela **WHEN** o celular gira e volta **THEN** `girarEVoltarDaUmaRespostaNova` passa em todas as 60 repetições no emulador com carga. A base roda as mesmas 60, com a mesma carga.
- [x] **AC-004** — **WHEN** a troca falha com exceção **THEN** o serviço para, como hoje, e nenhum `ImageReader` fica aberto.
- [x] **AC-005** — **AFTER** o conserto **THEN** a suíte Android inteira passa no emulador e no CI, sem mudança em arquivo de teste existente.

## Verificação

- AC-001: escala final por rotação no logcat (`WM_DEBUG_CONTENT_RECORDING`) e o quadro lido pela sonda.
- AC-002: a sonda descartável, fora do repositório.
- AC-003: 60 execuções por lado. O PR leva todas as contagens, com as falhas.
- AC-004: leitura do código.
- AC-005: `connectedDebugAndroidTest`; job `emulator` do CI repetido no SHA final, com todas as execuções no PR.
