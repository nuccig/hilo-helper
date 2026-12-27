---
id: 002
title: APK release, assinatura e o rascunho
status: pending
depends_on: []
covers: [AC-001, AC-002, AC-003, AC-004, AC-005, AC-006, AC-007, AC-008]
created: 2026-12-27
---

# 002 — APK release, assinatura e o rascunho

## File scope (disjoint)

`android/app/build.gradle.kts`, `empacotar/assinar_apk.sh` (novo), `.github/workflows/build.yml`, `.github/workflows/android.yml`.

## Governing skill

none.

## Coupling

A task 001 roda ao mesmo tempo e troca `VERSAO` para 1.4.0: não fixe a versão em nada. Só esta task usa o Gradle agora.

## Steps

1. **Gradle.** `versionCode` da fórmula do plan; menor ou correção acima de 99 é erro de build. No release, só `arm64-v8a`; no debug, as duas. `abiFilters` de `defaultConfig` e `buildTypes` se somam, confira no APK. `packaging.jniLibs.useLegacyPackaging = true`. Nenhuma `signingConfig` nova.
2. **`empacotar/assinar_apk.sh`.** O contrato está no plan. Estilo e rigor de `assinar_mac.sh`: `set -euo pipefail`, pasta temporária apagada no `trap`, erro claro quando falta um dos dois Secrets, base64 inválido ou senha errada. Roda no Ubuntu e no Git Bash do Windows (`apksigner.bat`). Acha o `build-tools` mais novo em `$ANDROID_HOME`. A senha nunca aparece em argumento nem em log. Mostra o SHA-256 do certificado.
3. **Job `android` no `build.yml`.** Siga os passos de preparo do `android.yml` (cartas, `android.preparar`, Java 17). `assembleRelease`, assinar, conferir, artefato `HiLo-Helper-Android` com `HiLo-Helper.apk`. Os Secrets entram só no `env` do passo que assina. Conferir: pacote, `versionName` igual a `VERSAO`, `versionCode`, só `arm64-v8a`, assinatura válida. `timeout-minutes` curto: o Windows espera por ele. Comentário no topo do job, como o do macOS.
4. **`draft-release`.** As regras do plan. O macOS continua idêntico. Um parágrafo do Android nas notas, no tom do macOS: precisa de Android 11 ou mais novo com processador ARM de 64 bits, só foi testado em emulador, relatos por "Tell me what broke" no menu, e o link `https://nuccig.github.io/hilo-helper/#android` para instalar. Sem o APK, a linha que diz que falta. A lista de arquivos opcionais não pode ficar copiada e colada mais que o necessário.
5. **`android.yml`.** `projeto.json` e `.github/ISSUE_TEMPLATE/**` nos `paths` (achado 9 do #40). O comentário do topo do arquivo continua verdadeiro.

## Acceptance check

- [ ] `assembleRelease` e o script com uma chave descartável criada em `%TEMP%\hilo24`: APK assinado, `aapt2 dump badging` e `apksigner verify --print-certs` no Report. Tamanho final em MB.
- [ ] O script nos outros casos: sem Secrets (debug, `assinado=false`, exit 0), só um (erro), senha errada (erro), base64 estragado (erro). Nada da chave sobra na pasta temporária, e a senha não aparece na saída.
- [ ] `versionCode` para 1.3.9, 1.4.0, 1.10.0 e 2.0.0 em ordem.
- [ ] Os passos `run` do `draft-release`, tirados do YAML e rodados no Git Bash com um `gh` de mentira que grava as chamadas: rascunho novo e existente × {APK assinado, APK de debug em tag, job vermelho, job cancelado} × com e sem zip do macOS. Em nenhum caso de debug ou de falha o APK vai para o release, e o instalador vai sempre. Uma falha do `gh` que não é "release not found" continua a parar o passo. Se o roteiro valer como teste, deixe-o fora do repositório e diga onde.
- [ ] O YAML abre num parser. `actionlint`, se existir na máquina.
