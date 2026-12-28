# Contexto comum das tasks — android-captura-painel

Leia também `.orquestrador/android-nucleo/CONTEXTO.md`: ambiente, OpenCV 5 e regras do porte. Ele vale aqui, com estas mudanças.

## Ambiente

- `android/gerado/` já está pronto. Rode `python -m android.preparar` de novo só se mudar `hol/visao.py`, `hol/motor.py` ou `hol/demo.py`.
- Git Bash troca caminhos: use `MSYS_NO_PATHCONV=1` com `adb`.
- Nunca chame `python` puro: ele trava. Use `.venv/Scripts/python`.
- Rode testes com `timeout`, saída em arquivo fora do repositório, e leia o exit code sem pipe.

## Emulador

- `emulator-5554`, AVD `hilo`, é compartilhado e tem o jogo com o login do dono.
- **Proibido:** abrir ou desinstalar `com.trivela.madfut` e `io.github.nuccig.hilo.spike`, apagar dados, reiniciar.
- Instale e remova só `io.github.nuccig.hilohelper` e o `.test` dele.
- A tela apaga sozinha, e tela bloqueada encerra a captura. Antes de um roteiro: `adb shell input keyevent KEYCODE_WAKEUP` e `adb shell wm dismiss-keyguard`.
- Antes de `screencap`, confira com `dumpsys activity activities` que a tela é do nosso app. Guarde imagens fora do repositório e diga onde no Report.
- Desfaça no fim qualquer ajuste do sistema (`settings`, `appops`, rotação).

## Código

- Telas e painel em Jetpack Compose. Só estas dependências novas: BOM `androidx.compose:compose-bom:2025.08.00`, `androidx.compose.foundation:foundation`, `androidx.activity:activity-compose:1.10.1` e, nos testes, `androidx.compose.ui:ui-test-junit4` com `ui-test-manifest` em debug. Sem Material, AppCompat, Navigation nem ViewModel. `compileSdk` fica em 35: versões mais novas pedem 36 ou mais.
- Confira a API do Compose na documentação antes de usar. Não escreva de memória.
- Kotlin em português, com os nomes do Python quando é porte. Comentário só para o que o código não diz.
- Todo texto que a pessoa lê vem de `hol/idiomas/`. Falta uma frase? Não invente: escreva no Report. O dono do arquivo é a task 002.
- Nenhum quadro é gravado em disco, nem em log, nem em teste. Só imagens das nossas telas.
- O gate do repositório continua verde: `.venv/Scripts/python -m hol.testes --completo`.

## O visual aprovado

`.orquestrador/android-prototipo/`: `capturas/*.png` a 1080x2400, `prototipo/base.css` (medidas em dp), `prototipo/painel.js`, `prototipo/telas.js`.
Cores: tinta `#231942`, fraco `#6a6385`, lilás `#e7e2f5`, roxo `#5b3fc0`, verde `#0a8045`, azul `#2459d6`, amarelo `#ffc23c` com `#3a2600`.
Tela do Pixel 7: 1080x2400, 2,625 px por dp. Faixa livre do painel: y de 1943 a 2337.
