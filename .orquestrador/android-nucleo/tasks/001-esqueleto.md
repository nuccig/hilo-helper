---
id: 001
title: Projeto, golden e CI, com um recorte lido de ponta a ponta
status: pending
depends_on: []
covers: [AC-004, AC-008, AC-009, AC-010, AC-011]
ears_pattern: WHEN/THEN
created: 2026-12-25
---

# Task 001 — Esqueleto que atravessa tudo

## Goal

`preparar.py` grava os golden do PC, o projeto compila, e um teste no emulador lê com o ONNX Runtime o
texto dos recortes de posição e o compara com o PC, local e no CI.

## File scope (disjoint)

- `android/**` menos os arquivos das tasks 002 a 005 (hub: Gradle, manifesto, `preparar.py`, `Ouro.kt`)
- `android/app/src/main/kotlin/Ocr.kt`: só a parte de reconhecimento (a 003 continua o arquivo)
- `android/app/src/androidTest/kotlin/Ouro.kt`, `ReconhecerTest.kt`
- `.github/workflows/android.yml`, `.gitignore`, `README.md` § Development, `CLAUDE.md` § Comandos e gate

## Governing skill

none

## Steps

1. Projeto Gradle: AGP 8.11.1, Kotlin 2.2.21, Gradle 8.13 com wrapper e `distributionSha256Sum`
   `20f1b1176237254a6fc204d8434196fa11a4cfb387567519c61556e8710aed78`. O spike tem um wrapper pronto:
   `git show FETCH_HEAD:android-spike/<arquivo>` depois de `git fetch origin pull/28/head`; para o `.jar`, redirecione
   para arquivo no Git Bash. Id e namespace `io.github.nuccig.hilohelper`, minSdk 30, target e compile 35,
   `abiFilters` arm64-v8a e x86_64, `noCompress` para `onnx`, `largeHeap`. Sem Activity.
2. Manifesto: remova com `tools:node="remove"` o provider `ai.onnxruntime.TelemetryInitializer` e as permissões
   `INTERNET` e `ACCESS_NETWORK_STATE`.
3. `android/preparar.py`, rodado da raiz com `.venv/Scripts/python -m android.preparar`. Grava em `android/gerado/`
   todos os grupos da tabela do `plan.md` § Dados e contratos, inclusive os que as tasks 002 a 005 vão usar.
   As contagens do manifesto saem da fonte (`len` da lista de arquivos), nunca de um número escrito à mão.
   Em JSON, o tipo do valor da dica se mantém: número para id, texto para tipo e posição.
   Rodadas: guarde o PNG e o quadro com barras pretas como PNG BGR sem perda (`cv2.imwrite`).
4. O build falha com mensagem clara ("run python -m android.preparar") se `android/gerado` não existir.
5. `Ocr.kt`: sessão de reconhecimento e `reconhecer(img)`. `Ouro.kt`: lê assets, JSON e PNG, e
   confere o manifesto. `ReconhecerTest.kt`: compara o texto lido com o golden de cada recorte com texto.
6. `android.yml`: em `pull_request` com `paths`: `android/**`, `hol/**`, `testes/**`,
   `requirements.txt`, `config.json`, `.github/workflows/android.yml`, `permissions: contents: read`,
   `ubuntu-latest`, timeout de 40 min. Passos: Python 3.14 e `requirements.txt`, cartas pelo mesmo trecho
   do `build.yml` (aqui a falta das cartas é erro), `preparar`, JDK 17, cache do Gradle, KVM,
   `reactivecircus/android-emulator-runner@v2` com api 35, `google_apis`, x86_64, `ram-size` 4096M,
   `working-directory: android`, `script: ./gradlew connectedDebugAndroidTest --console=plain`. Depois, um passo
   que lê os XML em `android/app/build/outputs/androidTest-results/connected/` e falha se o total for zero.
   Publique o relatório como artefato quando falhar. Comentário no topo: experimental, não segura o release.
7. README em inglês (§ Development: preparar, compilar, testar) e CLAUDE.md em português (as mesmas linhas de comando).

## Acceptance check

- [ ] `connectedDebugAndroidTest` verde no `hilo`, com contagem > 0.
- [ ] Um recorte apagado de `gerado/teste/ouro/img` deixa a suíte vermelha; recriado, verde. Cite as duas saídas.
- [ ] Um texto esperado trocado no JSON deixa a suíte vermelha.
- [ ] O manifesto mesclado do APK não tem `Telemetry`, `INTERNET` nem `ACCESS_NETWORK_STATE`; o provider aparece
      no manifesto do AAR (controle positivo).
- [ ] `git status --short --ignored` mostra `android/gerado` e os builds como ignorados.
- [ ] `.venv/Scripts/python -m hol.testes --completo` sai 0.

## Context

Leia `../CONTEXTO.md` antes: ambiente, emulador, API do OpenCV 5 e armadilhas do porte.
