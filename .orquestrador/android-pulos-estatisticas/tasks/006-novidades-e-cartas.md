---
id: 006
title: Novidades, cartas novas e o menu completo
covers: [AC-025, AC-026, AC-027, AC-028, AC-029, AC-030, AC-031, AC-032, AC-035, AC-040]
depends_on: [005]
skills: []
scope:
  - android/app/src/main/kotlin/{Novidades,Cartas,CapturaService,MainActivity,Textos}.kt
  - android/app/src/main/AndroidManifest.xml
  - android/app/build.gradle.kts
  - .github/workflows/android.yml
  - android/app/src/androidTest/kotlin/{NovidadesTest,CartasTest,CapturaTest,TelasTest}.kt
  - README.md
---

# 006 — Novidades e cartas novas

## O que fazer

1. **Frases do site no app.** Uma tarefa `Sync` do Gradle copia `site/idiomas/*.json` para uma pasta gerada de assets, dentro de `site/`: os nomes colidem com os de `hol/idiomas/`. Nada mais de `site/` entra no APK. `Textos.novidades(versao = BuildConfig.VERSAO)`: porte de `novidades()` (`hol/textos.py`), na ordem do arquivo. `android.yml` passa a disparar também em `site/idiomas/**`.
   `SITE_URL` de `projeto.json` entra em `BuildConfig`.
2. **`Novidades.kt`:** `tela-whats-new-en.png`. "All changes" abre `SITE_URL?lang=<idioma>#novidades`. Linha no menu depois da demonstração, só quando há frases.
3. **Abrir sozinha.** `abreAoIniciar` recebe `temNovidades`. `versao_vista` é gravada quando o app chega ao menu, como em `hol/painel.py:200-205`. Instalação nova vê o guia, não as novidades.
4. **`Cartas.kt`.** `cartasNovas` e `cartas_locais` como em `hol/rede.py:101-155`. A troca da pasta e a carga do `Ajudante` não podem se cruzar: uma trava só para a troca, nunca durante o download.
   Busca automática quando o app abre no menu, calada. "Update cards" (`menu.cartas`) mostra na própria linha `recado.procurando_cartas`, `recado.baixando_cartas`, `recado.cartas_ok` com a quantidade, ou `recado.cartas_erro`. Toque repetido não abre duas buscas.
5. **Leitura ligada.** Depois da troca, o serviço recarrega entre uma leitura e outra, na thread de leitura, e recomeça a rodada (`hol/app.py:501`). Se recarregar falhar, a base antiga continua e o log diz. Pedido que chega durante a carga inicial não se perde.
6. **Achado 8.** Na primeira tela o intervalo começa em 5 s, dobra a cada falha e para em 300 s, tanto sem internet quanto quando o pacote baixa e não instala. Voltar à tela tenta na hora. A conta do intervalo é uma função testável.
7. **Menu** na ordem de `tela-menu-en.png`, sem "Check for app updates".
8. **README** § Development: o que mudou no Android, em uma ou duas frases, no tom que está lá.

## Acceptance check

- [ ] `NovidadesTest`: a 1.4.0 tem três frases em cada idioma e a tela as mostra sem corte, a 412 e a 360 dp; uma versão sem frases dá lista vazia e tira o item do menu.
- [ ] `CartasTest`: versão maior baixa; igual ou menor, não; sem `cards.json`, nunca; intervalo 5, 10, 20 … 300. O servidor é trocável no teste, sem abrir HTTP no app.
- [ ] `CapturaTest`: trocar as cartas com a leitura ligada faz a leitura voltar a "procurando" com a base nova, sem cair, e a captura segue.
- [ ] No emulador, com `cards.json` de versão antiga: abrir o menu baixa o pacote de verdade; "Update cards" termina em "Cards up to date: N"; sem rede, a frase de erro; sem rede ao abrir, nada aparece. Religue a rede no fim.
- [ ] `TelasTest`: menu completo nos 5 idiomas, com cada estado da linha das cartas.
- [ ] `unzip -l` do APK: só os cinco JSON de `site/`.
- [ ] Gate do PC com 0. Capturas do menu e das novidades em en e ru, com o caminho no Report.
