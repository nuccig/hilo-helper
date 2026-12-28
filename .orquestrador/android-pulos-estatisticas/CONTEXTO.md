# Contexto comum das tasks — android-pulos-estatisticas

Leia também `.orquestrador/android-captura-painel/CONTEXTO.md`: ambiente, emulador, regras do código e o visual aprovado. Ele vale aqui, com estas mudanças.

## Mudanças

- **Jogo no emulador:** os subagentes não abrem `com.trivela.madfut`. Só o controller joga.
- **Um dispositivo:** exporte `ANDROID_SERIAL=emulator-5554`. Sem isso, `connectedDebugAndroidTest` roda em todo emulador ligado.
- **Rodar uma classe:** `./gradlew connectedDebugAndroidTest --console=plain -Pandroid.testInstrumentationRunnerArguments.class=io.github.nuccig.hilohelper.RunsTest`. A suíte inteira é do controller, no verify. Rode as classes que você tocou e as que dependem do que você mudou, numa só invocação.
- **SDK:** `ANDROID_HOME="$LOCALAPPDATA/Android/Sdk"`; `adb` está em `$ANDROID_HOME/platform-tools`. Nenhum dos dois está no ambiente.
- **Frases:** o dono de `hol/idiomas/` e `site/idiomas/` é a task 001. Ela já terminou quando a sua começa.
- **Testes não tocam o histórico de verdade:** use uma pasta em `cacheDir`, como `CartasTest`.
- **`dados/` dos testes não tem `cards.json`**, então a base deles nunca é trocada (regra `cartas_locais`).

## O visual aprovado

`.orquestrador/android-prototipo/capturas/tela-*.png` e `painel-run-over-*.png`, com as medidas em `prototipo/base.css` (em dp) e a estrutura em `prototipo/telas.js` e `painel.js`.
Cores novas: fim de run comum `#3b2a78`, fim bom `#6b2be0`, texto branco. Contraste medido em `memory/contraste.log`.
Todo alvo de toque tem 48 dp ou mais. Conteúdo longo rola. Leitor de tela: botão só com ícone tem nome.
