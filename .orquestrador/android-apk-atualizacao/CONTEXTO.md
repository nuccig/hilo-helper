# Contexto comum das tasks — android-apk-atualizacao

Leia `spec.md` e `plan.md` desta pasta. O plan tem os contratos entre as tasks. Leia também `.orquestrador/android-captura-painel/CONTEXTO.md` (ambiente, emulador, regras do código), com estas mudanças:

- **SDK:** `export ANDROID_HOME="$LOCALAPPDATA/Android/Sdk"`; `adb` está em `$ANDROID_HOME/platform-tools`, `apksigner` e `aapt2` em `$ANDROID_HOME/build-tools/35.0.0`. `export ANDROID_SERIAL=emulator-5554`.
- **Uma classe:** `./gradlew connectedDebugAndroidTest --console=plain -Pandroid.testInstrumentationRunnerArguments.class=io.github.nuccig.hilohelper.ProgramaTest`. A suíte inteira é do controller.
- O Gradle às vezes falha com "Could not move temporary workspace": é o antivírus. Rode de novo.
- `android/gerado/` e `dados/` já estão prontos.
- O jogo (`com.trivela.madfut`) não é aberto. Chave de teste, APK e captura ficam fora do repositório, numa pasta em `%TEMP%\hilo24`.
- Nada de `gh` que escreva, tag, release ou Secret.
- Texto que a pessoa lê: simples, sem jargão, no tom que já está no arquivo. O nome do jogo e os botões dele ficam em inglês.
- Comentário no código em português, só para o que o código não diz. O menor diff que resolve.
- Rode em paralelo, na mesma chamada, os comandos independentes. Dois Gradle ao mesmo tempo nesta árvore não pode.
- Fora do escopo: `DemoTest.girarEVoltarDaUmaRespostaNova` falha às vezes (#46), não o conserte nem o mude. `Ajudante.kt` e `Firme.kt` são da #47.
