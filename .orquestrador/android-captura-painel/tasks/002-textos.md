---
id: 002
title: Frases do Android nos 5 idiomas, conferidas pelo gate
status: pending
depends_on: []
covers: [AC-031]
ears_pattern: AFTER/THEN
created: 2026-12-25
---

# Task 002 — Frases do Android nos 5 idiomas

## Goal

Toda frase do app Android existe nos 5 idiomas, e o gate falha quando o Kotlin cita uma chave que não existe.

## File scope (disjoint)

- `hol/idiomas/{en,pt,es,de,ru}.json`
- `hol/testes.py`

## Governing skill

Nenhuma. Não use Gradle nem emulador: a task 001 roda ao mesmo tempo.

## Steps

1. Acrescente as chaves da tabela aos 5 arquivos, no fim, na mesma ordem. Copie os textos sem mudar.
2. Em `hol/testes.py`, `testar_textos`: toda chave citada no Kotlin de `android/app/src/main/kotlin/` existe em `en.json`, inclusive como prefixo de `.um`/`.varios` ou de chave montada na hora (`"estado.$status.titulo"`).
3. Toda chave que termina em `.android` tem a chave base, como o teste do `.mac`.
4. O checkout sem `android/` (o app instalado) não pode quebrar o teste.

| Chave | en | pt | es | de | ru |
| --- | --- | --- | --- | --- | --- |
| `selo.experimental.android` | experimental | experimental | experimental | experimentell | эксперимент |
| `estado.procurando.ajuda.android` | Open Higher or Lower. | Abra o Higher or Lower. | Abre Higher or Lower. | Öffne Higher or Lower. | Открой Higher or Lower. |
| `estado.sem_numero.ajuda.android` | I'll try again in a moment. | Tento de novo em instantes. | Lo intento de nuevo enseguida. | Ich versuche es gleich noch einmal. | Сейчас попробую ещё раз. |
| `estado.janela_pequena.titulo.android` | Screen too small | Tela pequena | Pantalla pequeña | Bildschirm zu klein | Экран слишком мал |
| `estado.janela_pequena.ajuda.android` | Open the game in full screen. | Abra o jogo em tela cheia. | Abre el juego en pantalla completa. | Öffne das Spiel im Vollbild. | Открой игру на весь экран. |
| `estado.erro_captura.titulo.android` | Can't see the screen | Não vejo a tela | No veo la pantalla | Bildschirm nicht sichtbar | Не вижу экран |
| `estado.erro_captura.ajuda.android` | Stop the reading and start again. | Pare a leitura e comece de novo. | Para la lectura y empieza de nuevo. | Stoppe das Lesen und starte neu. | Останови чтение и начни заново. |
| `demo.ABAIXO.texto.android` | Now the question is about PAC and the current card is very fast. Compare the clues in the panel with the circles here: if they differ, don't trust the answer. | Agora a pergunta é sobre PAC, e a carta atual é muito rápida. Compare as dicas do painel com os círculos daqui: se forem diferentes, não confie na resposta. | Ahora la pregunta es sobre PAC y la carta actual es muy rápida. Compara las pistas del panel con los círculos de aquí: si son distintas, no te fíes de la respuesta. | Jetzt geht es um PAC und die aktuelle Karte ist sehr schnell. Vergleiche die Hinweise im Panel mit den Kreisen hier. Wenn sie unterschiedlich sind, vertraue der Antwort nicht. | Теперь вопрос про PAC, а текущая карта очень быстрая. Сравни подсказки на панели с кружками здесь: если они отличаются, не доверяй ответу. |
| `android.parou.titulo` | Reading stopped | Leitura parada | Lectura parada | Lesen beendet | Чтение остановлено |
| `android.parou.ajuda` | Android ended the screen capture. | O Android encerrou a captura de tela. | Android terminó la captura de pantalla. | Android hat die Bildschirmaufnahme beendet. | Android прекратил захват экрана. |
| `android.parou.botao` | Start again | Começar de novo | Empezar de nuevo | Neu starten | Начать заново |
| `android.painel.abrir` | Open panel | Abrir painel | Abrir panel | Panel öffnen | Открыть панель |
| `android.painel.encolher` | Shrink panel | Encolher painel | Encoger panel | Panel verkleinern | Свернуть панель |
| `android.intro` | Higher or lower? HiLo Helper tells you which is likely. | Maior ou menor? O HiLo Helper diz o mais provável. | ¿Mayor o menor? HiLo Helper te dice lo más probable. | Höher oder niedriger? HiLo Helper sagt dir, was wahrscheinlich ist. | Выше или ниже? HiLo Helper подскажет, что вероятнее. |
| `android.promessa` | It never taps the game and never saves your screen. | Ele nunca toca no jogo e nunca salva a sua tela. | Nunca toca el juego ni guarda tu pantalla. | Die App tippt nie im Spiel und speichert nie deinen Bildschirm. | Он не нажимает ничего в игре и не сохраняет твой экран. |
| `android.sobrepor.titulo` | Display over other apps | Sobrepor a outros apps | Mostrar sobre otras apps | Über anderen Apps einblenden | Поверх других приложений |
| `android.sobrepor.texto` | So the panel can sit on top of the game. | Para o painel ficar em cima do jogo. | Para que el panel quede encima del juego. | Damit das Panel über dem Spiel liegen kann. | Чтобы панель была поверх игры. |
| `android.notificacao.titulo` | Notifications | Notificações | Notificaciones | Benachrichtigungen | Уведомления |
| `android.notificacao.texto` | So you can stop the reading from the notification. | Para você parar a leitura pela notificação. | Para que puedas parar la lectura desde la notificación. | Damit du das Lesen über die Benachrichtigung stoppen kannst. | Чтобы остановить чтение из уведомления. |
| `android.captura.titulo` | Screen capture | Captura de tela | Captura de pantalla | Bildschirmaufnahme | Захват экрана |
| `android.captura.texto` | So the app can read the clues. Android asks every time you start. | Para o app ler as dicas. O Android pergunta toda vez que você começa. | Para que la app lea las pistas. Android pregunta cada vez que empiezas. | Damit die App die Hinweise lesen kann. Android fragt bei jedem Start. | Чтобы приложение читало подсказки. Android спрашивает при каждом запуске. |
| `android.permitido` | Allowed | Permitido | Permitido | Erlaubt | Разрешено |
| `android.permitir` | Allow | Permitir | Permitir | Erlauben | Разрешить |
| `android.baixando` | Downloading the cards… | Baixando as cartas… | Descargando las cartas… | Karten werden geladen… | Скачиваю карты… |
| `android.baixado` | {a} of {n} MB | {a} de {n} MB | {a} de {n} MB | {a} von {n} MB | {a} из {n} МБ |
| `android.cartas_prontas` | Cards ready | Cartas prontas | Cartas listas | Karten bereit | Карты готовы |
| `android.continuar` | Continue | Continuar | Continuar | Weiter | Продолжить |
| `android.comecar` | Start reading | Começar a leitura | Empezar a leer | Lesen starten | Начать чтение |
| `android.servico.canal` | Reading | Leitura | Lectura | Lesen | Чтение |
| `android.servico.titulo` | HiLo Helper is reading the screen | O HiLo Helper está lendo a tela | HiLo Helper está leyendo la pantalla | HiLo Helper liest den Bildschirm | HiLo Helper читает экран |
| `android.servico.parar` | Stop | Parar | Parar | Stoppen | Остановить |

## Acceptance check

- [ ] `.venv/Scripts/python -m hol.testes --completo` sai com exit 0.
- [ ] Teste negativo: um arquivo Kotlin temporário com `"android.nao_existe"` deixa o gate vermelho. Apague-o depois.
- [ ] Teste negativo: uma chave a menos em `ru.json` deixa o gate vermelho. Desfaça depois.

## Context

- `CONTEXTO.md` desta run. `hol/textos.py` não muda: o PC ignora as chaves do Android.
- Chaves que já existem e servem: `menu.bug.mac` (não use, é do Mac), `menu.demo`, `menu.idioma`, `cafe`, `menu.versao`, `tutorial.voltar`, `tutorial.avancar`, `demo.*`, `estado.*`, `frase.*`, `palavra.*`.
- Acrescente também `menu.bug.android` com o texto de `menu.bug.mac` de cada idioma.
