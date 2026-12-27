---
id: 001
title: Textos, site, documentos e versão 1.4.0
status: pending
depends_on: []
covers: [AC-018, AC-019, AC-020, AC-021, AC-022, AC-023]
created: 2026-12-27
---

# 001 — Textos, site, documentos e versão 1.4.0

## File scope (disjoint)

`hol/idiomas/*.json`, `hol/__init__.py`, `hol/testes.py`, `site/index.html`, `site/app.js`, `site/estilo.css`, `site/idiomas/*.json`, `.github/ISSUE_TEMPLATE/bug_*.yml`, `CHANGELOG.md`, `README.md`, `.claude/skills/fechar-rodada/SKILL.md`.

## Governing skill

none.

## Coupling

O gate vai exigir `HiLo-Helper.apk` em `.github/workflows/build.yml`, que é da task 002, rodando ao mesmo tempo. Não edite o workflow. Se o gate cair só nisso, diga no Report.

## Steps

1. **Frases do app** (comece por aqui, a 003 depende): as três chaves novas do plan, nos 5 idiomas.
2. **Versão:** `VERSAO = "1.4.0"`, `CHANGELOG.md` e o `<h3>1.4.0 <time datetime="2026-12-27">` do site, juntos. As três frases `novidades.140.*` do Android já existem; use-as no `index.html` e copie as inglesas no `CHANGELOG.md`. Junte `novidades.140.dicas`, como primeira linha da versão nos JSON e na página: "Windows and macOS: when the same clue is read twice in a round, the answer now comes from the most reliable reading." O parágrafo do topo do `CHANGELOG.md` continua verdadeiro.
3. **Site, topo:** botão `data-link="apk"` com `baixar.android` ("Download for Android") depois do de macOS, vazado como ele. Embaixo, uma linha `miudo` com o selo e um link para `#android`, como a do Mac: o app roda no mesmo celular do jogo. O link em `app.js`: `releases/latest/download/HiLo-Helper.apk`. Veja o PR #41.
4. **Site, instalação:** a linha "Android" na lista `sistemas`, com selo, requisitos (Android 11 ou mais novo, processador ARM de 64 bits) e tamanho, e o botão. Tamanho: peça a medida à 002 só pelo plan; escreva "About 80 MB" e diga no Report para o controller conferir.
   Bloco `<div id="android">` depois do `#mac`, com a mesma forma: título com selo; um parágrafo (experimental, só testado em emulador, nunca num celular de verdade; se algo quebrar, o item do menu `menu.bug.android`; lê a tela no próprio celular e não guarda imagem); passos:
   1. Baixar e abrir `HiLo-Helper.apk` no celular.
   2. Permitir instalar apps desta fonte. O Android avisa que o navegador não pode instalar apps desconhecidos: tocar em Settings, ligar "Allow from this source" e voltar. O Play Protect pode avisar ou pedir uma verificação do app. O aviso aparece porque o app não vem da Play Store. Só seguir se baixou desta página. O código é público.
   3. Permitir o que o app pede: aparecer sobre outros apps, notificações, e a captura de tela, que o Android pede a cada vez.
   4. Tocar em "Start reading" (`android.comecar`) e abrir Higher or Lower. O painel flutua sobre o jogo.
   E um `<details>` de atualizar e desinstalar: o menu mostra "Update to version…" quando há versão nova; tocar, e confirmar no Android; na primeira vez o Android pede para permitir que o HiLo Helper instale apps; números e ajustes continuam. Desinstalar apaga cartas e números.
   Na seção `#usar`, uma frase com link para `#android`: quem joga no Android pode usar o app no próprio celular, sem PC.
   Os nomes de botões do Android em cada idioma: use os termos do próprio Android nesse idioma. O que você não puder confirmar, diga no Report.
5. **README:** bloco "Download for Android" com o selo, como o do macOS; "On an Android phone (experimental)" em Install; a frase de Private vale também para o celular; § New version (três arquivos no rascunho, o que acontece sem o APK, o parágrafo de cada sistema nas notas); § Android (experimental) deixa de dizer que não há APK e cita a atualização pelo menu; § "Android signing" no molde de "macOS signing". A linha do scrcpy fica.
   Comandos da assinatura, rodados numa pasta fora do repositório; confira cada um antes de escrever (o `keytool` vem do JDK 17):
   `keytool -genkeypair -storetype PKCS12 -keystore hilo-android.p12 -alias hilo -keyalg RSA -keysize 4096 -validity 36500 -dname "CN=HiLo Helper"`, `base64 -w0 hilo-android.p12 | gh secret set ANDROID_CERT_P12 -R nuccig/hilo-helper`, `gh secret set ANDROID_CERT_PASSWORD -R nuccig/hilo-helper`.
   Diga com força: guardar o `.p12` e a senha em dois lugares; sem eles, ninguém atualiza sem desinstalar e perder os números. Sem os Secrets o build passa, com assinatura de debug, e o APK não entra no release.
6. **Formulários:** o exemplo vira "Windows 11, macOS 15, Android 15".
7. **`fechar-rodada`:** onde ela fala do parágrafo de macOS nas notas, vale também o do Android. Só isso.
8. **`hol/testes.py`:** `testar_site` cobra `HiLo-Helper.apk` em `site/app.js`, `README.md` e `.github/workflows/build.yml`, e que o bloco do Android cite `menu.bug.android` e `android.comecar` de cada idioma; `testar_rede` cobra "Android" no exemplo do formulário. Prove que cada checagem falha sem a mudança.

## Acceptance check

- [ ] Gate com exit 0 (ou só a pendência da 002).
- [ ] Site servido localmente (`projeto.json` copiado para `site/`, que é ignorado pelo git): topo, lista, bloco `#android` e novidades nos 5 idiomas, a 1280 e a 375 px, sem rolagem lateral e sem texto cortado. Capturas em `%TEMP%\hilo24\site`, olhadas uma a uma. Chrome headless serve; `.orquestrador/android-prototipo/prototipo/capturar.mjs` mostra como a casa faz.
- [ ] Capturas do topo antes (de `origin/main`) e depois.
- [ ] O selo e o botão nos fundos verde, azul e amarelo do topo continuam legíveis.
