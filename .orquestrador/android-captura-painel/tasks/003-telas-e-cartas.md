---
id: 003
title: Primeira tela, menu, download das cartas e textos
status: pending
depends_on: [001, 002]
covers: [AC-007, AC-008, AC-009, AC-010, AC-028, AC-029, AC-030]
ears_pattern: WHERE/WHEN/THEN
created: 2026-12-25
---

# Task 003 — Primeira tela, menu, download das cartas e textos

## Goal

O app abre, pede as permissões, baixa as cartas e chega ao menu, em qualquer dos 5 idiomas.

## File scope (disjoint)

- `android/app/build.gradle.kts`, `android/app/src/main/AndroidManifest.xml`, `android/app/src/main/res/**`
- `android/app/src/main/assets/fontes/*`
- `android/app/src/main/kotlin/`: `Textos.kt`, `Estilo.kt`, `Cartas.kt`, `Ajuda.kt`, `MainActivity.kt`
- `android/app/src/androidTest/kotlin/`: `TextosTest.kt`, `CartasTest.kt`, `AjudaTest.kt`, `TelasTest.kt`

## Governing skill

Nenhuma.

## Steps

1. **Gradle.** `hol/idiomas` vira asset. `versionName` e `BuildConfig.VERSAO` vêm de `hol/__init__.py`; `REPO` e `BMC_URL`, de `projeto.json`. Não copie nenhum valor. Ligue o Compose com as versões do `CONTEXTO.md`: plugin `org.jetbrains.kotlin.plugin.compose` 2.2.21 e `buildFeatures.compose`. Meça o APK antes e depois e escreva os dois tamanhos no Report.
2. **Fontes.** Converta `site/fontes/*.woff2` para TTF num venv fora do repositório (`fonttools`, `brotli`; tire `flavor`). Leve os `OFL-*.txt` junto. São variáveis: Anybody tem `wdth` e `wght`, Atkinson tem `wght`. Nenhuma tem cirílico: o texto russo cai na fonte do sistema, no peso certo. No Compose, `Font(path, assetManager, weight, style, variationSettings)` lê a fonte variável dos assets; confira o cirílico numa captura.
   `Estilo.kt` guarda cores, fontes e os poucos componentes comuns (botão, texto). O painel da task 005 usa os mesmos.
3. **`Textos.kt`.** `t(chave, valores)` e `tn(chave, n)` como em `hol/textos.py`. `<chave>.android` ganha de `<chave>`. Idioma: o escolhido, senão o do celular, senão inglês. A escolha fica em `SharedPreferences`. Troca de idioma avisa quem estiver na tela.
4. **`Cartas.kt`.** Porte de `instalar_cartas` e `baixar_cartas` de `hol/rede.py`: `cards.json`, `cards.zip`, sha256, `dados.novo` → `dados`, volta atrás em erro. Recuse caminho fora da pasta, zip sem `cartas.json` legível e tamanho absurdo. Só HTTPS. Progresso em MB. Agente: `HiLo-Helper/<versão> (+https://github.com/<REPO>)`. Falhou: tente de novo a cada 5 s enquanto a tela estiver aberta.
   O download acontece só quando não há cartas. Cartas novas depois são da #23.
5. **Primeira tela.** `MainActivity` é uma `ComponentActivity` com `setContent`. Como `tela-first-run-en.png`, sem o botão "See how". "Continue" aparece no pé só com as duas permissões dadas e as cartas prontas. O estado volta a ser conferido em `onResume`. Notificação: `POST_NOTIFICATIONS` existe do Android 13 em diante; antes, vale `areNotificationsEnabled`. Se o Android não mostra mais o pedido, "Allow" abre os ajustes de notificação do app.
   Sem internet: `estado.sem_cartas.titulo` e `.ajuda` no lugar do progresso.
6. **Menu.** Como `tela-menu-en.png`, só com: começar, demonstração, idioma, café, versão e "Tell me what broke". Se faltar permissão ou cartas ao abrir ou ao começar, volta para a primeira tela.
   Começar e demonstração chamam `PedirCaptura` (task 004) e `Demo` (task 006). Até lá, não os ligue: diga no Report como ficou.
7. **`Ajuda.kt`.** O link do bug, como `url_issue` em `hol/rede.py`: `template`, `title`, `version`, `os`, `language`, `details` (`bug.modelo`). `os` é `Android 15 (API 35), Google Pixel 7`.
8. **Manifesto.** `INTERNET` volta. `ACCESS_NETWORK_STATE` e a telemetria continuam fora: confira no manifesto final (`merged_manifests`), porque as bibliotecas novas também declaram coisas. `android:allowBackup="false"` fica. Ícone: a seta dupla do PC (`hol/painel.py`, "janela"), em vetor. Só retrato para as nossas telas.
9. Sem cortes de texto nos 5 idiomas a 412 e a 360 dp. Áreas de toque de 48 dp. Conteúdo longo rola. Respeite as barras do sistema: no Android 15 o app desenha atrás delas.

## Acceptance check

- [ ] `CartasTest`: sha errado, zip com `../`, zip sem base e troca que falha deixam a base antiga intacta; um pacote bom (o `cards.zip` dos testes) instala.
- [ ] `AjudaTest`: os parâmetros do link, decodificados, nos 5 idiomas; `template` aponta para um arquivo que existe.
- [ ] `TextosTest`: `.android` ganha, `{campos}` são trocados, idioma desconhecido vira inglês, a escolha sobrevive a reabrir.
- [ ] `TelasTest`: nos 5 idiomas, nenhum texto cortado na primeira tela e no menu.
- [ ] No emulador, instalado do zero: a primeira tela baixa as cartas de verdade, cada permissão muda o estado ao voltar, "Continue" leva ao menu, reabrir vai direto ao menu.
- [ ] Capturas das duas telas nos 5 idiomas, fora do repositório, com o caminho no Report.

## Context

- `CONTEXTO.md` desta run. Os assets de várias pastas se juntam na raiz: `en.json` e `clubes/` ficam lado a lado.
- O pacote de cartas tem 3,6 MB; o "50 MB" do protótipo é inventado.
- `connectedDebugAndroidTest` desinstala o app no fim. Para capturas, use `installDebug` e `adb`.
