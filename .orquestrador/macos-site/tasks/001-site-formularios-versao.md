---
id: 001
title: Site, bug forms and version 1.3.0
status: pending
depends_on: []
covers: [AC-001, AC-002, AC-003, AC-004, AC-006, AC-007, AC-008, AC-012, AC-013]
ears_pattern: WHEN/THEN
created: 2026-12-25
---

# Task 001 — site, formulários e versão

## Goal

O site mostra o app de Mac nos 5 idiomas, e o Windows continua como estava.

## File scope (disjoint)

- `site/index.html`, `site/estilo.css`, `site/app.js`, `site/idiomas/{en,pt,es,de,ru}.json`
- `.github/ISSUE_TEMPLATE/bug_{en,pt,es,de,ru}.yml`
- `CHANGELOG.md`, `hol/__init__.py`, `hol/testes.py`

## Governing skill

none

## Known cross-task coupling

A 002 edita `README.md` e `build.yml` ao mesmo tempo. O teste do nome do zip lê os dois.

## Steps

1. `site/app.js`: em `links`, crie `mac` com `${repo}/releases/latest/download/HiLo-Helper-macOS.zip`. Não mude `baixar`.
2. `site/index.html`, no topo: depois do `<p class="miudo" data-t="baixar.detalhe">`, um `<p class="miudo">` com um
   link para `#mac` e o texto `mac.topo`.
3. `site/index.html`, lista `.sistemas`: a linha do macOS mostra "macOS", o selo (`mac.selo`), os requisitos
   (`mac.requisitos`, em `.miudo`) e o botão `data-link="mac" data-t="baixar.botao"`. A linha do Windows não muda.
4. `site/index.html`, depois do `<ol class="passos">` do Windows e dentro de `#instalar`: um bloco com `id="mac"`, título
   `mac.titulo` com o selo, `mac.texto` e um `<ol class="passos">` com 4 passos. Os títulos dos passos ficam um nível
   abaixo do título do bloco. No passo 2 entra `mac.2.porque` depois do texto. No passo 4 entram dois parágrafos:
   `mac.4.iphone`, e `mac.4.android` seguido do link `scrcpy` para
   `https://github.com/Genymobile/scrcpy/blob/master/doc/macos.md`. Depois dos passos, um `<details>` com
   `mac.mais.titulo` e `mac.mais.texto`.
5. `site/index.html`, `#novidades`: versão 1.3.0, data 2026-12-25, com `novidades.130.mac`, antes da 1.2.0.
6. `site/estilo.css`: `.selo` em pílula, `#3a2600` sobre `#ffc23c`. O link do topo herda a cor do texto. Reuse o que
   existe. Nada rola para o lado em 375 px, nos 5 idiomas. O selo e o botão não quebram no meio da palavra.
7. `site/idiomas/*.json`: tire `baixar.mac`. Ponha as chaves da tabela abaixo, `mac.*` depois de `instalar.3.texto` e
   `novidades.130.mac` antes de `novidades.120.novidades`. Mude só essas linhas: formato e ordem do resto ficam iguais.
8. Formulários: `placeholder` do campo `os` vira `"Windows 11, macOS 15"` nos 5. Nada mais muda.
9. `hol/__init__.py`: `VERSAO = "1.3.0"`. `CHANGELOG.md`: a versão 1.3.0 (2026-12-25) com a frase de `novidades.130.mac`
   em inglês. No topo do arquivo, uma linha: `Lines that start with a system name are only for that system. Up to 1.2.0, everything is for Windows.`
10. `hol/testes.py`, sem função nova quando couber nas que existem:
    - `HiLo-Helper-macOS.zip` aparece em `site/app.js`, `README.md` e `build.yml`;
    - em cada idioma, `mac.texto` cita `menu.bug.mac` e `mac.3.texto` cita `tutorial.abrir_ajustes` de `hol/idiomas`;
    - em cada formulário, o campo `os` cita Windows e macOS;
    - no Mac, `url_issue()` leva `os` começando por `macOS `. Se um teste já prova isso, não repita: cite-o no Report.

## Textos

Use as frases como estão. Se uma delas não couber ou estiver errada, escreva isso em `Desvios`; não reescreva em silêncio.

### en

- `mac.topo`: Have a Mac? There's an experimental version.
- `mac.selo`: Experimental
- `mac.requisitos`: Apple Silicon (M1 or later), macOS 15 or later. About 110 MB.
- `mac.titulo`: On a Mac
- `mac.texto`: This version is experimental: nobody on the project has a Mac, so it was never tried on a real one. Reports are what gets it fixed. If something breaks, open Menu, "Tell me what broke" in the app, or use the bug form on this page.
- `mac.1.titulo`: Download and open the file
- `mac.1.texto`: Click Download in the macOS row above. If HiLo-Helper-macOS.zip is still zipped, double-click it. Drag HiLo Helper to the Applications folder and open it.
- `mac.2.titulo`: Get past the macOS warning
- `mac.2.texto`: macOS will probably say it couldn't check the app. Close the warning without moving the app to the Trash. Open System Settings, Privacy & Security, scroll down to Security and click "Open Anyway". The button stays there for about an hour after you try to open the app. macOS asks for your Mac password.
- `mac.2.porque`: The warning appears because Apple hasn't checked the app, which takes a paid account. Only continue if you downloaded the file from this page. The source code is public.
- `mac.3.titulo`: Allow screen recording
- `mac.3.texto`: The app reads the window that shows your phone, and macOS requires a permission for that. In step 2 of the app's guide, click "Open settings" and turn on HiLo Helper. Then quit the app and open it again.
- `mac.4.titulo`: Show your phone on the Mac
- `mac.4.iphone`: iPhone: open iPhone Mirroring, which comes with macOS, and keep the iPhone locked and near the Mac. It needs iOS 18 or later and isn't available in the European Union.
- `mac.4.android`: Android: turn on USB debugging as in the Android steps further down, connect the cable and run this free program in Terminal:
- `mac.mais.titulo`: Updating and uninstalling on a Mac
- `mac.mais.texto`: On a Mac the app doesn't update itself: click "New version", download the new file and replace the one in Applications. To uninstall, drag HiLo Helper from Applications to the Trash. The cards and records stay in ~/Library/Application Support/HiLo Helper.
- `novidades.130.mac`: macOS (experimental): first version for Mac, for Apple Silicon and macOS 15 or later. Nobody has tried it on a real Mac yet. If something breaks, tell us in Menu, "Tell me what broke".

### pt

- `mac.topo`: Tem um Mac? Há uma versão experimental.
- `mac.selo`: Experimental
- `mac.requisitos`: Apple Silicon (M1 ou mais novo), macOS 15 ou mais novo. Cerca de 110 MB.
- `mac.titulo`: No Mac
- `mac.texto`: Esta versão é experimental: ninguém do projeto tem um Mac, então ela nunca foi testada num Mac de verdade. São os relatos que permitem consertar. Se algo falhar, abra Menu, "Conte o que quebrou" no app, ou use o formulário de bug desta página.
- `mac.1.titulo`: Baixe e abra o arquivo
- `mac.1.texto`: Clique em Baixar na linha do macOS, acima. Se o HiLo-Helper-macOS.zip ainda estiver compactado, dê dois cliques nele. Arraste o HiLo Helper para a pasta Aplicativos e abra.
- `mac.2.titulo`: Passe pelo aviso do macOS
- `mac.2.texto`: O macOS deve dizer que não conseguiu verificar o app. Feche o aviso sem mover o app para o Lixo. Abra Ajustes do Sistema, Privacidade e Segurança, desça até Segurança e clique em "Abrir Mesmo Assim". O botão fica lá por cerca de uma hora depois que você tenta abrir o app. O macOS pede a senha do Mac.
- `mac.2.porque`: O aviso aparece porque a Apple não verificou o app, o que exige uma conta paga. Só continue se você baixou o arquivo desta página. O código é público.
- `mac.3.titulo`: Libere a gravação de tela
- `mac.3.texto`: O app lê a janela que mostra o seu celular, e o macOS exige uma permissão para isso. No passo 2 do guia do app, clique em "Abrir ajustes" e ligue o HiLo Helper. Depois feche o app e abra de novo.
- `mac.4.titulo`: Mostre o celular no Mac
- `mac.4.iphone`: iPhone: abra o Espelhamento do iPhone, que já vem no macOS, e deixe o iPhone bloqueado e perto do Mac. Precisa do iOS 18 ou mais novo e não está disponível na União Europeia.
- `mac.4.android`: Android: ligue a Depuração USB como nos passos de Android mais abaixo, conecte o cabo e rode este programa grátis no Terminal:
- `mac.mais.titulo`: Atualizar e desinstalar no Mac
- `mac.mais.texto`: No Mac o app não se atualiza sozinho: clique em "Nova versão", baixe o arquivo novo e substitua o que está em Aplicativos. Para desinstalar, arraste o HiLo Helper de Aplicativos para o Lixo. As cartas e os registros ficam em ~/Library/Application Support/HiLo Helper.
- `novidades.130.mac`: macOS (experimental): primeira versão para Mac, com Apple Silicon e macOS 15 ou mais novo. Ninguém testou num Mac de verdade ainda. Se algo falhar, avise em Menu, "Conte o que quebrou".

### es

- `mac.topo`: ¿Tienes un Mac? Hay una versión experimental.
- `mac.selo`: Experimental
- `mac.requisitos`: Apple Silicon (M1 o posterior), macOS 15 o posterior. Unos 110 MB.
- `mac.titulo`: En un Mac
- `mac.texto`: Esta versión es experimental: nadie del proyecto tiene un Mac, así que nunca se ha probado en uno real. Los informes son lo que permite arreglarla. Si algo falla, abre Menú, "Cuenta qué falló" en la app, o usa el formulario de errores de esta página.
- `mac.1.titulo`: Descarga y abre el archivo
- `mac.1.texto`: Haz clic en Descargar en la fila de macOS, más arriba. Si HiLo-Helper-macOS.zip sigue comprimido, haz doble clic en él. Arrastra HiLo Helper a la carpeta Aplicaciones y ábrelo.
- `mac.2.titulo`: Pasa el aviso de macOS
- `mac.2.texto`: macOS probablemente dirá que no pudo verificar la app. Cierra el aviso sin mover la app a la Papelera. Abre Ajustes del Sistema, Privacidad y seguridad, baja hasta Seguridad y haz clic en "Abrir igualmente". El botón sigue ahí cerca de una hora después de intentar abrir la app. macOS pide la contraseña del Mac.
- `mac.2.porque`: El aviso aparece porque Apple no ha verificado la app, lo que exige una cuenta de pago. Continúa solo si descargaste el archivo de esta página. El código es público.
- `mac.3.titulo`: Permite la grabación de pantalla
- `mac.3.texto`: La app lee la ventana que muestra tu móvil, y macOS exige un permiso para eso. En el paso 2 de la guía de la app, haz clic en "Abrir ajustes" y activa HiLo Helper. Luego cierra la app y vuelve a abrirla.
- `mac.4.titulo`: Muestra tu móvil en el Mac
- `mac.4.iphone`: iPhone: abre Duplicación del iPhone, que viene con macOS, y deja el iPhone bloqueado y cerca del Mac. Necesita iOS 18 o posterior y no está disponible en la Unión Europea.
- `mac.4.android`: Android: activa la Depuración USB como en los pasos de Android de más abajo, conecta el cable y ejecuta este programa gratis en Terminal:
- `mac.mais.titulo`: Actualizar y desinstalar en un Mac
- `mac.mais.texto`: En el Mac la app no se actualiza sola: haz clic en "Nueva versión", descarga el archivo nuevo y reemplaza el que está en Aplicaciones. Para desinstalarla, arrastra HiLo Helper de Aplicaciones a la Papelera. Las cartas y los registros quedan en ~/Library/Application Support/HiLo Helper.
- `novidades.130.mac`: macOS (experimental): primera versión para Mac, con Apple Silicon y macOS 15 o posterior. Nadie la ha probado todavía en un Mac real. Si algo falla, avísanos en Menú, "Cuenta qué falló".

### de

- `mac.topo`: Du hast einen Mac? Es gibt eine experimentelle Version.
- `mac.selo`: Experimentell
- `mac.requisitos`: Apple Silicon (M1 oder neuer), macOS 15 oder neuer. Etwa 110 MB.
- `mac.titulo`: Auf dem Mac
- `mac.texto`: Diese Version ist experimentell: Niemand im Projekt hat einen Mac, deshalb wurde sie noch nie auf einem echten Mac getestet. Nur durch Meldungen lassen sich Fehler beheben. Wenn etwas nicht geht, öffne in der App Menü → „Sag, was nicht geht“ oder nutze das Fehlerformular auf dieser Seite.
- `mac.1.titulo`: Datei herunterladen und öffnen
- `mac.1.texto`: Klicke oben in der Zeile „macOS“ auf „Herunterladen“. Wenn HiLo-Helper-macOS.zip noch gepackt ist, doppelklicke darauf. Ziehe HiLo Helper in den Ordner „Programme“ und öffne die App.
- `mac.2.titulo`: Die macOS-Warnung bestätigen
- `mac.2.texto`: macOS meldet wahrscheinlich, dass die App nicht überprüft werden konnte. Schließe die Warnung, ohne die App in den Papierkorb zu legen. Öffne Systemeinstellungen → Datenschutz & Sicherheit, scrolle zu „Sicherheit“ und klicke auf „Dennoch öffnen“. Die Schaltfläche bleibt nach dem Öffnungsversuch etwa eine Stunde sichtbar. macOS fragt nach deinem Mac-Passwort.
- `mac.2.porque`: Die Warnung erscheint, weil Apple die App nicht überprüft hat; dafür ist ein kostenpflichtiges Konto nötig. Fahre nur fort, wenn du die Datei von dieser Seite heruntergeladen hast. Der Quellcode ist öffentlich.
- `mac.3.titulo`: Bildschirmaufnahme erlauben
- `mac.3.texto`: Die App liest das Fenster, in dem dein Handy angezeigt wird, und macOS verlangt dafür eine Erlaubnis. Klicke in Schritt 2 der Anleitung in der App auf „Einstellungen öffnen“ und aktiviere HiLo Helper. Beende danach die App und öffne sie erneut.
- `mac.4.titulo`: Handy auf dem Mac anzeigen
- `mac.4.iphone`: iPhone: Öffne die iPhone-Synchronisierung, die zu macOS gehört, und lass das iPhone gesperrt in der Nähe des Mac. Nötig ist iOS 18 oder neuer. In der Europäischen Union ist die Funktion nicht verfügbar.
- `mac.4.android`: Android: Aktiviere USB-Debugging wie in den Android-Schritten weiter unten, schließe das Kabel an und starte dieses kostenlose Programm im Terminal:
- `mac.mais.titulo`: Auf dem Mac aktualisieren und deinstallieren
- `mac.mais.texto`: Auf dem Mac aktualisiert sich die App nicht selbst: Klicke auf „Neue Version“, lade die neue Datei herunter und ersetze die App in „Programme“. Zum Deinstallieren ziehe HiLo Helper aus „Programme“ in den Papierkorb. Die Karten und Protokolle bleiben in ~/Library/Application Support/HiLo Helper.
- `novidades.130.mac`: macOS (experimentell): erste Version für den Mac, für Apple Silicon und macOS 15 oder neuer. Bisher hat sie niemand auf einem echten Mac getestet. Wenn etwas nicht geht, melde es unter Menü → „Sag, was nicht geht“.

### ru

- `mac.topo`: У тебя Mac? Есть экспериментальная версия.
- `mac.selo`: Экспериментально
- `mac.requisitos`: Apple Silicon (M1 или новее), macOS 15 или новее. Около 110 МБ.
- `mac.titulo`: На Mac
- `mac.texto`: Это экспериментальная версия: ни у кого в проекте нет Mac, поэтому на настоящем Mac её ещё не проверяли. Исправить ошибки помогают только сообщения о них. Если что-то не работает, открой в приложении Меню, «Расскажи, что сломалось», или форму на этой странице.
- `mac.1.titulo`: Скачай и открой файл
- `mac.1.texto`: Нажми «Скачать» в строке macOS выше. Если HiLo-Helper-macOS.zip ещё не распакован, дважды щёлкни по нему. Перетащи HiLo Helper в папку «Программы» и открой.
- `mac.2.titulo`: Пройди предупреждение macOS
- `mac.2.texto`: macOS, скорее всего, скажет, что не удалось проверить приложение. Закрой предупреждение, не перемещая приложение в Корзину. Открой Системные настройки, «Конфиденциальность и безопасность», прокрути до раздела «Безопасность» и нажми «Все равно открыть». Кнопка остаётся там примерно час после попытки открыть приложение. macOS попросит пароль от Mac.
- `mac.2.porque`: Предупреждение появляется, потому что Apple не проверяла приложение: для этого нужен платный аккаунт. Продолжай, только если файл скачан с этой страницы. Исходный код открыт.
- `mac.3.titulo`: Разреши запись экрана
- `mac.3.texto`: Приложение читает окно, в котором виден твой телефон, и macOS требует для этого разрешение. На шаге 2 руководства в приложении нажми «Открыть настройки» и включи HiLo Helper. Затем закрой приложение и открой его снова.
- `mac.4.titulo`: Выведи телефон на экран Mac
- `mac.4.iphone`: iPhone: открой «Видеоповтор iPhone», он входит в macOS, и держи iPhone заблокированным рядом с Mac. Нужна iOS 18 или новее. В Европейском союзе функция недоступна.
- `mac.4.android`: Android: включи отладку по USB, как в шагах для Android ниже, подключи кабель и запусти в Терминале эту бесплатную программу:
- `mac.mais.titulo`: Обновление и удаление на Mac
- `mac.mais.texto`: На Mac приложение не обновляется само: нажми «Новая версия», скачай новый файл и замени приложение в папке «Программы». Чтобы удалить HiLo Helper, перетащи его из «Программ» в Корзину. Карты и записи останутся в ~/Library/Application Support/HiLo Helper.
- `novidades.130.mac`: macOS (экспериментально): первая версия для Mac с Apple Silicon и macOS 15 или новее. На настоящем Mac её ещё никто не проверял. Если что-то сломается, сообщи через Меню, «Расскажи, что сломалось».

## Acceptance check

- [ ] `.venv/Scripts/python -m hol.testes --completo` sai com 0. Enquanto a 002 não terminar, o teste do nome do zip pode
      falhar por causa do README: diga isso no Report.
- [ ] Nenhum valor antigo de `site/idiomas/*.json` mudou, fora a chave `baixar.mac`, que saiu.
- [ ] `git diff site/app.js` não toca a linha `baixar`.
- [ ] Os novos testes falham quando o texto é estragado: prove um deles e desfaça.

## Context

- Prévia do site: `cp projeto.json site/` e `python -m http.server -d site`. Apague `site/projeto.json` no fim.
- Comentários do código em português, curtos, como os que existem. O site é HTML, CSS e JS puros, sem dependência.
- `textos.novidades()` lê as chaves `novidades.<versão sem pontos>.*` para a janela do app. O teste exige a versão
  atual no `CHANGELOG.md`, no `index.html` e nos 5 idiomas.
- O controller tira as capturas. Não grave imagem no repositório.
