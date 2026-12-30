---
id: 001
title: Tempos de leitura no relato do app
status: pending
depends_on: []
covers: [AC-001, AC-002, AC-003, AC-004, AC-005, AC-010]
created: 2026-12-30
---

# 001 — Tempos de leitura no relato do app

## File scope (disjoint)

`android/app/src/main/kotlin/{Tempos,CapturaService,Firme,Ajuda}.kt`, `android/app/src/androidTest/kotlin/{TemposTest,AjudaTest,CapturaTest}.kt`, `hol/idiomas/*.json`.

## Governing skill

none. Modelos no repositório: `Firme.kt` (conta com a hora dada) e `hol/rede.py` `_detalhes` (linhas depois de `bug.modelo`).

## Steps

1. **`Tempos.kt`:** a conta de uma resposta, com as horas recebidas de fora. Guarda só em memória as respostas de D1 (ver a spec). Acesso de duas threads: a da leitura e a principal.
2. **Início:** quando `Firme` recomeça (`desde` passa a ser a hora desta leitura), começa uma resposta nova. A hora de início é a de D2 (ver a spec).
3. **Cada leitura pronta** soma uma leitura e guarda o maior `msOcr` e o maior `msDicas` de `Leitor`. Leitura que não ficou pronta não conta e não entra nos tempos.
4. **Fim:** em `naTela { responder(vale) }`, depois de `painel.mostrar`. Só a primeira resposta da pergunta conta. Grave os cinco números numa linha `tempo: …` no logcat (`MARCA`), para a medida; nada do jogo entra nela. Se `naTela` descarta a resposta, nada é guardado.
5. **`mudou`** soma uma mudança do painel. A mudança que a própria resposta causa não entra.
6. **`Ajuda.urlIssue`:** sem respostas, `details` é igual a `t("bug.modelo")`. Com respostas, o modelo sem as quebras do fim, uma linha em branco, o título e uma linha `- …` por resposta. Segundos com uma casa decimal.
7. **Frases** ao lado de `bug.dicas`, nos 5 idiomas:

| | `bug.tempos` | `bug.tempo` |
| --- | --- | --- |
| en | Reading times of the last answers: | {total} s from the screen change to the answer; readings: {leituras}; text: {ocr} s; clue images: {dicas} s; panel moved or resized: {painel} |
| pt | Tempos de leitura das últimas respostas: | {total} s da mudança da tela até a resposta; leituras: {leituras}; texto: {ocr} s; imagens das dicas: {dicas} s; painel mudou de lugar ou tamanho: {painel} |
| es | Tiempos de lectura de las últimas respuestas: | {total} s desde el cambio de pantalla hasta la respuesta; lecturas: {leituras}; texto: {ocr} s; imágenes de las pistas: {dicas} s; el panel cambió de lugar o tamaño: {painel} |
| de | Lesezeiten der letzten Antworten: | {total} s vom Bildschirmwechsel bis zur Antwort; Lesevorgänge: {leituras}; Text: {ocr} s; Hinweisbilder: {dicas} s; Panel verschoben oder Größe geändert: {painel} |
| ru | Время чтения последних ответов: | {total} с от смены экрана до ответа; чтений: {leituras}; текст: {ocr} с; картинки подсказок: {dicas} с; панель сдвинулась или изменила размер: {painel} |

## Acceptance check

- [ ] `TemposTest`, com horas dadas: uma leitura; várias leituras até a resposta; tela parada antes da pergunta nova; leitura que não ficou pronta no meio; painel que muda no intervalo e fora dele; resposta descartada; limite de D1.
- [ ] `AjudaTest`: sem respostas, `details` igual a hoje; com respostas, título e linhas, nos 5 idiomas.
- [ ] Um teste com o serviço de verdade e a demonstração: depois de uma resposta, `Tempos` tem os cinco números, e o tempo total é maior que o do OCR. Ele sobrevive à parada do serviço.
- [ ] `FirmeTest` e `CapturaTest` verdes, sem mudar valor esperado.
- [ ] `.venv/Scripts/python -m hol.testes --completo` com exit 0.

## Context

- `export ANDROID_HOME="$LOCALAPPDATA/Android/Sdk" ANDROID_SERIAL=emulator-5554`. Emulador ligado, `android/gerado/` e `dados/` prontos. Mudou frase: rode `.venv/Scripts/python -m android.preparar` antes do gradle.
- Uma classe: `cd android && ./gradlew connectedDebugAndroidTest --console=plain -Pandroid.testInstrumentationRunnerArguments.class=io.github.nuccig.hilohelper.TemposTest`. Saída em arquivo fora do repositório, exit code sem pipe. Pouco espaço no AVD: se a instalação falha, desinstale `io.github.nuccig.hilohelper` e `.test`.
- Não abra nem desinstale `com.trivela.madfut` e `io.github.nuccig.hilo.spike`. Não reinicie nem desligue o emulador. Nada de force-stop no instalador.
- `Image.timestamp` usa o relógio de `System.nanoTime`; `agora()` usa `elapsedRealtime`.
- D2 em `CapturaService.ler`: entre duas leituras seguidas, sem parar, o início é a hora da captura da leitura anterior. Se entre elas o laço viu a tela igual (`diferenca < 1.2`, ou `capturar` sem quadro novo quando `nanoTime() >= mudouEm`, sem arraste e com a tela acesa), o início é a hora do quadro (`vista`). Os 500 ms sem captura depois de `mudou` não são "tela igual": eles contam.
- Comentário em português, só para o que o código não diz. O menor diff que resolve.
