---
id: 001
title: Instalador só com o menu na frente, e download em primeiro plano
status: pending
depends_on: []
covers: [AC-001, AC-002, AC-003, AC-004, AC-005, AC-006, AC-007, AC-008, AC-009]
created: 2026-12-28
---

# 001 — Instalador só com o menu na frente, e download em primeiro plano

## File scope (disjoint)

`android/app/src/main/kotlin/{Programa,MainActivity,BaixarService}.kt`, `android/app/src/main/AndroidManifest.xml`, `android/app/src/androidTest/kotlin/ProgramaTest.kt`, `hol/idiomas/*.json`.

## Governing skill

none. Modelo do serviço e da notificação: `CapturaService.kt`. Regras de código: `.orquestrador/android-captura-painel/CONTEXTO.md`, seção "Código".

## Steps

1. **`Programa.kt`:** `naFrente(instalar: ((File) -> Unit)?)`, sincronizada, chamada por `MainActivity` em `onResume` e `onPause`. O fim do download guarda o APK e tenta abrir. Abrir exige os dois, e tira o APK da espera antes de chamar `instalar`. Se `instalar` lança, a linha vai a `FALHOU`, no download e na volta ao menu. Sem o menu na frente, a linha fica em `NOVA`. `tocar` perde o parâmetro `instalar` e ganha `segurar: (Boolean) -> Unit = {}`: `true` antes do download, `false` no `finally`. `esquecer` limpa também a espera e o menu.
2. **`BaixarService.kt`:** `onStartCommand` chama `startForeground` com `FOREGROUND_SERVICE_TYPE_DATA_SYNC` e devolve `START_NOT_STICKY`. Exceção em `startForeground`: log e `stopSelf`. `onTimeout(startId, tipo)`: `stopSelf`. Notificação com `R.drawable.aviso`, `setOngoing`, exibição imediata no Android 12+, canal próprio `IMPORTANCE_LOW`, id 2 (o 1 é de `CapturaService`), e toque que abre `MainActivity` sem criar outra por cima. Uma função no companion liga e desliga com `startService` e `stopService`; falha ao ligar não derruba o app.
3. **Manifesto:** `FOREGROUND_SERVICE_DATA_SYNC` e o serviço, não exportado, `foregroundServiceType="dataSync"`.
4. **`android.baixar.canal`** ao lado de `android.baixando_versao`, nos 5 idiomas: en "App update", pt "Atualização do app", es "Actualización de la app", de "App-Update", ru "Обновление приложения".

## Acceptance check

- [ ] `ProgramaTest`: menu fora da frente no fim do download → nada abre e a linha é `NOVA`; a volta abre uma vez, sem novo download; a segunda volta não abre; `instalar` que lança na volta → `FALHOU`; menu na frente → abre como hoje; `segurar` recebe `true` e depois `false` no sucesso e na falha. Os casos antigos continuam, só com a chamada nova.
- [ ] Mutação: sem a condição do menu na frente, um teste falha.
- [ ] `ProgramaTest`, `TelasTest` e `NovidadesTest` verdes no `hilo`.
- [ ] `.venv/Scripts/python -m hol.testes --completo` com exit 0.

O roteiro de ponta a ponta no emulador é do controller.

## Context

- `export ANDROID_HOME="C:/Users/gustavo/AppData/Local/Android/Sdk" ANDROID_SERIAL=emulator-5554`. O emulador já está ligado. `android/gerado/` e `dados/` estão prontos.
- Uma classe: `cd android && ./gradlew connectedDebugAndroidTest --console=plain -Pandroid.testInstrumentationRunnerArguments.class=io.github.nuccig.hilohelper.ProgramaTest`. Mais de uma: separe por vírgula. Saída em arquivo fora do repositório, exit code sem pipe.
- Não abra nem desinstale `com.trivela.madfut` e `io.github.nuccig.hilo.spike`. Não reinicie o emulador.
- "Na frente" é resumed, não started: com o pedido de captura por cima, o menu ainda conta como visível (medido).
- O instalador na frente pausa o menu, e fechá-lo o retoma: por isso o APK sai da espera antes de `instalar`.
- Comentário em português, só para o que o código não diz. O menor diff que resolve.
