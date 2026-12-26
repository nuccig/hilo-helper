# HiLo Helper — notas para agentes

App Python com tkinter para Windows. macOS e Android estão em andamento, como experimentais.
Visão geral, pastas e release: `README.md` § Development.

## Comandos e gate

Preparar um checkout novo (worktree incluso). Não use `instalar.bat` em sessão de agente: ele termina em `pause`.

```bash
py -3.14 -m venv .venv
.venv/Scripts/python -m pip install -r requirements.txt
.venv/Scripts/python -m hol.dados    # cartas e imagens, cerca de 50 MB; ou copie a pasta dados/ de outro checkout
```

Gate obrigatório antes de commit e antes de tirar um PR do draft. Rode sem pipe e leia o exit code.
`--completo` falha quando falta a base de cartas; sem ele os testes de leitura são pulados em silêncio.

```yaml
verify_gate:
  - .venv/Scripts/python -m hol.testes --completo
```

O CI (`.github/workflows/build.yml`) roda em PR e em tag `v*`. Push na `main` não dispara build.

Android (experimental, `android/`): precisa de JDK 17, `ANDROID_HOME`, emulador API 35 e `dados/`. Fora do gate acima.

```bash
.venv/Scripts/python -m android.preparar                               # preparar: regrava android/gerado
cd android && ./gradlew assembleDebug --console=plain                  # compilar
cd android && ./gradlew connectedDebugAndroidTest --console=plain      # testar no emulador
```

## Trabalho e PRs

- Remote `origin`, base `main`. O mesmo repositório também atende pelo nome `publico`.
- Body do PR: "Fixed / Checked / Not confirmed". Merge com merge commit, nunca squash.
- Mudança visual, no app ou no site: o PR leva capturas e espera o dono olhar.
- Merge na `main` que toca `site/**` ou `projeto.json` publica o site (workflow `Site`).
- Release (tag e publicar): só com o ok do dono, e o ok vale para uma versão. Publicar atualiza todo app instalado.
- Jobs de plataforma experimental (macOS, Android) nunca seguram o release do Windows.
- Todo texto do app e do site existe nos 5 idiomas (`hol/idiomas/`, `site/idiomas/`). O gate confere.
- Print inteiro do jogo não entra no repositório nem em issue. Só recortes de dica, em `testes/dicas`.
- Resposta a quem relatou um bug: só o retorno do que foi corrigido. Não peça nada à pessoa.
- Fim de rodada: skill `/fechar-rodada`.

## Issue Source

source: GitHub
