---
name: fechar-rodada
description: Fim de rodada do HiLo Helper. Mergeia os PRs verdes (PRs de sub-issue de fase mergeiam na branch da fase, que vai para a main inteira no fim), limpa os worktrees e o emulador, confere as ações manuais (Secrets, release, cartas), classifica quickwins nas issues do GitHub e atualiza a página local "Ordem das próximas issues". Use em /fechar-rodada ou quando o dono pedir "orquestre o merge", "limpe as worktrees" ou "atualize a página da rodada".
---

# Fechar rodada

Esta skill fixa a ordem e as receitas do fim de rodada. As regras moram em outras casas; aqui só
há ponteiros para elas. Rode os passos na ordem. Não pule passo: um passo sem nada a fazer vira
uma linha "nada" no relatório.

## Casas das regras

| Regra | Casa |
| --- | --- |
| Gate local (`verify_gate`) e preparo do checkout | `CLAUDE.md` § Comandos e gate |
| Body do PR, merge commit, mudança visual, site, release | `CLAUDE.md` § Trabalho e PRs |
| Passos de uma versão nova (tag, rascunho, publicar) | `README.md` § New version |
| Cartas novas | `README.md` § New cards |
| Parágrafos de macOS e de Android no rascunho e nome do sistema no `CHANGELOG.md` e nas `novidades` | `README.md` § New version. O texto dos parágrafos mora em `.github/workflows/build.yml`. |
| Assinatura de commit e de PR | instrução de atribuição da sessão |

## Constantes

- Repo `nuccig/hilo-helper`, base `main`, remote `origin`. O MCP do GitHub pode falhar: use `gh` e avise.
- Site: `https://nuccig.github.io/hilo-helper/`. Publicado pelo workflow `Site` em push na `main` que toca `site/**` ou `projeto.json`.
- Issues: GitHub (`CLAUDE.md` § Issue Source). Issue-mãe de fase leva a label `fase`. Relato de usuário leva a label `bug`.
- Label `quickwin`; se não existir, crie com
  `gh label create quickwin --color 0e8a16 --description "Correção pequena, uma área, sem decisão"`.
- Prioridade: labels `priority:high`, `priority:medium` e `priority:low`. Label ausente: crie com `gh label create`.
- Sub-issue e bloqueio são nativos do GitHub. O `gh` 2.90 não tem flag para eles: use `gh api`.
  - Mãe de uma issue: `gh api repos/nuccig/hilo-helper/issues/<N>/parent --jq .number` (404 = sem mãe).
  - Filhas: `gh api repos/nuccig/hilo-helper/issues/<N>/sub_issues --jq '.[] | {number, state, title}'`.
  - Bloqueios: `gh api repos/nuccig/hilo-helper/issues/<N>/dependencies/blocked_by --jq '.[] | {number, state}'`.
- Checkout principal: a primeira linha de `git worktree list`. Só ele tem a página da rodada.
- Página da rodada: `.rodada/index.html` no checkout principal, ignorada pelo git.
- Worktrees do Orca: `~/orca/workspaces/madfut/`.
- Emulador Android: o AVD do projeto se chama `hilo`. AVD de outro projeto não é usado nem apagado.
- Runs novas: `--model claude-opus-5-6 --effort medium`.
- Branches órfãs que o dono mandou manter: nenhuma ainda.

## Autonomia

| A skill faz sozinha | A skill pergunta |
| --- | --- |
| Merge de PR todo verde, sem mudança visual e sem tocar `site/**` ou `projeto.json` | Merge de PR com mudança visual: o dono olha as capturas antes |
| Merge de PR de sub-issue na branch da fase, nas mesmas condições | Merge na `main` que toca `site/**` ou `projeto.json`: publica o site |
| Abrir a branch e o PR da fase | Merge do PR da fase na `main` |
| `git merge origin/main` na branch da fase | Tag e publicação de uma versão: o ok vale para uma versão |
| Rerun de flake fora do diff, uma vez | Merge com Check vermelho de verdade |
| Limpeza do PR mergeado | Branch órfã: apagar ou manter |
| Fechar o emulador sem run aberta (passo 4.1) | Ação manual sem prova: feita ou não |
| Labels `quickwin` e `priority:*` nas issues | Quais runs abrir agora |
| Atualizar a página da rodada | — |

Erro de código no PR não é mecânico. A skill não corrige: o PR fica aberto e a sessão dona recebe
aviso por `SendMessage`. Todas as perguntas saem juntas, numa só chamada, no passo 9.

## Fase: branch da fase

Fase = issue-mãe com a label `fase`, com as sub-issues dela. Descubra a mãe pela consulta da
constante. A fase vai para a `main` inteira, num merge só.

1. Branch da fase: `fase/<mãe>-<slug>`, cortada de `origin/main`. A skill cria e faz push antes da primeira run.
   - PR da fase: base `main`, draft, título `Fase <mãe>: <nome>`, body com `Closes #<mãe>`.
   - O GitHub recusa PR sem commit: o PR da fase abre logo depois do primeiro merge de sub-issue.
2. PR de sub-issue tem base na branch da fase. Sub-issues sem bloqueio entre si rodam em paralelo.
3. Na rodada, o PR de sub-issue verde mergeia na branch da fase (passo 2). A onda seguinte parte da
   branch da fase com a anterior dentro.
4. A cada rodada, se a `main` andou: `git merge origin/main` na branch da fase e push. Sem force-push.
5. Fim da fase: toda sub-issue da mãe tem PR mergeado na branch da fase ou está fechada como `not planned`.
   Aí o PR da fase sai do draft e segue o passo 2.5.
6. O merge na branch da fase não publica nada: o site e o release só saem da `main`.
7. Issue sem mãe segue o fluxo normal: base `main`, merge na rodada.

## Passo 1 — Inventário

1. `gh pr list --state open --json number,title,headRefName,baseRefName,isDraft,mergeable`.
   - Agrupe por `baseRefName`: `main` ou a branch de cada fase (seção acima).
   - PR de sub-issue com base `main` está errado: `gh pr edit N --base <branch-da-fase>` e aviso à sessão dona.
2. `orca worktree list`. Filtre pelo repo `madfut`. O campo `comment` diz o estado da run.
3. `ListAgents`. Anote a sessão dona de cada PR e se ela está `idle`.
4. `git fetch origin --prune`, `git branch --list`, `git ls-remote --heads origin`.

## Passo 2 — Merge

### 2.1 Evidência por PR

Há uma onda por base: a `main` e cada branch de fase. O PR da fase entra na onda da `main` só
com a fase fechada. Monte uma linha por PR. Cada item vem de uma medida, nunca de um resumo.

1. Check: `gh pr view N --json statusCheckRollup`. O job `windows` precisa de `SUCCESS`. Job sem steps
   é falha de billing, não de código.
   - Job de plataforma experimental (`macos`, `android`, quando existirem): vermelho bloqueia só PR da
     fase daquela plataforma. Nos outros PRs vai para o relatório e não segura o merge.
2. O que o diff toca: `git diff --name-only origin/<base>...origin/<branch>`. A base é a `main` ou a branch da fase.
   - Tela do app (`hol/painel.py`, `hol/tutorial.py`, `hol/demo.py`, `hol/estatisticas.py`,
     `hol/novidades.py`, telas em `android/`) ou `site/**`: mudança visual. O PR precisa ter capturas
     e o merge vira pergunta do passo 9.
   - `site/**` ou `projeto.json` com base `main`: o merge publica o site. Pergunta do passo 9.
   - `VERSAO` em `hol/__init__.py`: é o bump de um release. Só entra com o ok daquela versão.
   - Imagem nova fora de `testes/dicas`, `hol/referencias` e `site/`: confira que não é print do jogo.
     Print inteiro do jogo bloqueia o merge.
3. Body do PR no formato da casa ("Fixed / Checked / Not confirmed"). O que está em "Not confirmed" vai para o relatório.
4. Sessão dona: precisa estar `idle`. Sessão ativa ainda pode fazer push.

### 2.2 Gate combinado

1. Use um checkout preparado (`.venv` e `dados/`, `CLAUDE.md` § Comandos e gate).
2. `git switch -c merge-check/<dd-mm> origin/main`. Na onda de uma fase, parta de `origin/<branch-da-fase>`
   e use `merge-check/<dd-mm>-fase-<mãe>`.
3. Faça `git merge --no-edit origin/<branch>` de cada PR. Um PR com conflito sai da onda e vai para o relatório.
4. Rode `pwsh ~/.claude/skills/orquestrador/scripts/run-gate.ps1` na raiz. Leia o `summary.json`, não o terminal.
5. Rode o gate em background. Faça o passo 2.1 enquanto ele roda.
6. Quando `android/` existir, a onda da fase Android roda também os testes dela, no emulador (a receita mora no `CLAUDE.md`).

### 2.3 Conserto mecânico

- Flake: o teste que falhou está fora do diff do PR. Rode `gh run rerun <run-id> --failed` uma vez. Falhou de novo: é vermelho de verdade.
- Build de tag parado na etapa "Install, launch and uninstall" por mais de 2 minutos: `gh run cancel <id>`;
  se não pegar, `gh api -X POST repos/nuccig/hilo-helper/actions/runs/<id>/force-cancel`; depois `gh run rerun <id>`.
- Conflito em `CHANGELOG.md` ou nos arquivos de idioma entre dois PRs verdes: mergeie um, faça
  `git merge origin/<base>` na branch do outro, rode o gate e faça push com `git push origin HEAD:refs/heads/<branch>`.
  Comente o ajuste no PR.

### 2.4 Merge

1. O PR precisa estar verde em todos os itens de 2.1 e no gate combinado.
2. Rode `gh pr merge N --merge`. Nunca `--squash`. Não use `--delete-branch`: o passo 4 apaga.
3. Anote o commit e a hora: `gh pr view N --json mergeCommit,mergedAt`.

### 2.5 PR da fase fechada

Branch aberta por dias colide com a `main` sem conflito textual. Antes do merge:

1. `git merge origin/main` na branch da fase e push.
2. Rode o gate completo no HEAD da branch da fase (passo 2.2, item 4).
3. Fase com bump de `VERSAO`: confira contra a última versão publicada (`gh release view --json tagName`)
   e contra o `CHANGELOG.md` e as `novidades` do site.
4. `gh pr ready N`. Rode 2.1. Commit novo na branch pede o gate de novo.
5. Tudo verde: o merge na `main` é pergunta do passo 9. Com o sim, siga 2.4 e o passo 3.

## Passo 3 — Pós-merge

Este passo vale para merge na `main`. Merge na branch da fase não publica nada.

1. Site, quando o merge tocou `site/**` ou `projeto.json`:
   - Execução: `gh run list --workflow Site --limit 1 --json conclusion,headSha,url`.
   - Sonda: `curl -s -o /dev/null -w '%{http_code}' https://nuccig.github.io/hilo-helper/` → `200`.
   - Botão de download novo: o arquivo que ele aponta precisa existir no último release publicado
     (`gh release view --json assets --jq '.assets[].name'`). Se não existe, avise no topo do relatório.
2. Push na `main` não roda o build. A prova do código mergeado é o build do PR e o gate combinado.
3. Versão pendente: compare `VERSAO` de `hol/__init__.py` na `main` com `gh release view --json tagName`.
   `VERSAO` maior que a última tag: a opção "publicar a versão X" entra na pergunta 4 do passo 9.
   - Com o sim: siga `README.md` § New version e rode o gate antes da tag. O build da tag cria o release em rascunho.
   - Ao trocar as notas, mantenha os parágrafos de macOS e de Android do rascunho (`README.md` § New version).
   - Troque as notas pelo formato dos releases anteriores e só então publique.
4. Quando houver sonda, comente o resultado no PR.
   - Escreva o body num arquivo do scratchpad com `Write`.
   - Rode `gh pr comment N --body-file <arquivo>`.
5. Uma verificação que só dá para fazer depois (aparelho real, Mac de um testador, teste do dono) vira ação manual com prova.

## Passo 4 — Limpeza

1. Para cada PR mergeado, confira o worktree.
   - `rtk proxy git -C <worktree> status --porcelain` e `git -C <worktree> log @{u}..HEAD`.
2. Worktree limpo: `orca worktree rm --worktree branch:<branch>`.
3. Sobrou só arquivo não rastreado em `.orquestrador/`, `.venv/` ou `dados/`: repita com `--force`.
4. Sobrou outra coisa: não remova. O caso vai para o relatório.
5. Apague as branches: `git push origin --delete <branch>` e `git branch -D <branch>`.
6. Rode `git worktree prune`. Apague a `merge-check/<dd-mm>`.
7. Confira com `ls` na pasta dos workspaces e com `orca worktree list`.
   - Pasta vazia que dá "busy" está presa pelo Orca. Fechar a sessão não basta.
   - Vira ação manual: remover o workspace no app do Orca. Prova: `orca worktree list` sem ele.
8. Órfãs: são as branches sem PR aberto, fora da `main` e fora da lista de manter. Vão para o passo 9.
   - Branch de fase com sub-issue aberta não é órfã.

### 4.1 Emulador

Ao fim da rodada não sobra emulador ligado, fora o de uma run aberta.

1. Liste: `adb devices`. Run aberta é a que tem worktree em `orca worktree list` e issue da fase Android.
2. Sem run aberta usando: `adb -s <serial> emu kill`.
3. Daemon do Gradle, quando `android/` existir: `android/gradlew --stop`.
4. Só o AVD da constante é do projeto. AVD de outro projeto fica intocado. Print ou quadro do jogo
   salvo fora do repositório durante um teste: apague.

## Passo 5 — Ações manuais

A lista mora na página da rodada (passo 8), na seção Pendências manuais. Cada item tem uma linha `prova:` com o
comando que mostra se a ação foi feita.

1. Rode a prova de cada item.
2. Prova positiva: o item sai da lista e entra em "Nesta rodada", com o resultado medido.
3. Item sem prova possível (uma decisão, um backup de chave) vai para o passo 9.
4. Item novo só entra com a prova escrita. Exemplos de prova:
   - `gh secret list --json name --jq '.[].name'` (chave ou certificado guardado nos Secrets).
   - `gh release view <tag> --json isDraft,assets` (release publicado, arquivo anexado).
   - `gh run list --workflow Cards --limit 1 --json conclusion,createdAt` (cartas novas).
   - `gh pr view N --json state`.
   - `gh issue view N --json state`.

## Passo 6 — Issues

1. `gh issue list --state open --json number,title,labels,createdAt --limit 200`.
2. Conte as abertas por fase. A fase de uma sub-issue é a mãe dela (consulta da constante).
3. Liste as issues novas desde a rodada anterior (`createdAt`). Relato de usuário (`bug`) ganha uma linha própria.
4. Quickwin precisa cumprir os cinco critérios:
   - causa e correção descritas na issue;
   - uma área de código só;
   - sem tela nova e sem frase nova (toda frase existe nos 5 idiomas);
   - a prova cabe no gate: sem aparelho, sem Mac e sem o jogo real;
   - sem decisão do dono.
5. Faça a triagem pelo título primeiro. Leia a descrição só das candidatas.
6. `gh issue edit N --add-label quickwin`. Tire com `--remove-label quickwin` da issue que deixou de cumprir.

## Passo 7 — Próximos passos

1. Agrupe os quickwins em ondas sem arquivo em comum. Preveja os arquivos pela descrição da issue.
2. Runs grandes: monte a lista a cada rodada. Nada vem da rodada anterior nem de lista fixa.
   - Fases abertas: `gh issue list --label fase --state open`.
   - Sub-issue candidata: aberta, sem bloqueio aberto (consulta da constante) e sem depender do dono.
   - Bloqueio vence a prioridade: issue bloqueada por issue aberta não é candidata.
   - Ordem entre fases: `priority:*` da mãe; no empate, a mãe mais antiga.
   - Ordem dentro da fase: `priority:high`, `priority:medium`, `priority:low`, sem label. No empate, a issue mais antiga.
   - Sugira até 4 runs em paralelo, sem arquivo em comum. Só uma run por vez usa o emulador Android.
   - Issue com label `bug` e `priority:high` fura a fila, mesmo fora de fase.
   - Issue que só espera uma decisão do dono vira opção da pergunta 4 do passo 9 ("decidir #N: <opção A> ou <opção B>").
   - Fase sem candidata ganha uma linha com o que trava: decisão, aprovação de protótipo, chave nos Secrets, onda anterior ou run aberta.
   - Quickwins não ocupam vaga: saem nas ondas do item 1.
3. Dê a cada run o prompt pronto: `/orquestrador <slug> "<descrição>" [--quick] --issue <N>`.
   - Acrescente sempre: "Antes de tudo, prepare o checkout como manda o CLAUDE.md § Comandos e gate."
4. Abrir uma run só acontece depois da resposta do passo 9. O comando é:

   ```bash
   orca worktree create --repo path:<checkout principal> \
     --name hilo-<N>-<slug> --base-branch origin/main --no-parent \
     --agent claude --model claude-opus-5-6 --effort medium --prompt "<prompt>" \
     --issue <N> --comment "<o que a run faz>"
   ```

   O id `claude` vem de `orca skills get orca-cli`. Sem `--no-parent`, o worktree novo vira filho do worktree atual.
   `--model` e `--effort` são obrigatórios. Sem eles o Orca usa o default dele, e as runs paralelas batem no limite de uso.

   Run de sub-issue de fase:
   - Sem branch da fase ainda: crie (seção Fase) antes de abrir a run.
   - Troque `--base-branch origin/main` por `--base-branch origin/<branch-da-fase>`.
   - Acrescente ao prompt: "Sub-issue de fase: crie o draft com `gh pr create --draft --base <branch-da-fase>`.
     Não mergeie: a `/fechar-rodada` mergeia na branch da fase."

5. Run que usa o emulador: acrescente ao prompt "use o AVD `hilo`; confira com `adb devices` se outra run usa o emulador".

## Passo 8 — Página da rodada

A página é um HTML local, ignorado pelo git. Nada é publicado: não use a tool `Artifact`.

1. Edite sempre o arquivo da constante, no checkout principal. Ele não existe nos worktrees.
2. Copie o arquivo para `.rodada/index.vN.bak.html` antes de editar. Guarde só a última cópia.
   - Arquivo ausente: escreva do zero, com um `<style>` no próprio arquivo e sem recurso externo.
3. Mantenha as seções nesta ordem:
   1. Nesta rodada: PRs mergeados com a sonda, e ações manuais feitas.
   2. Pendências manuais: cada uma com a linha `prova:`.
   3. Quickwins: as ondas do passo 7.
   4. Próximas runs: na ordem do passo 7, e uma linha para cada fase travada.
   5. Fases: uma lane por fase aberta, com as sub-issues, o bloqueio de cada uma e o que já está na branch da fase.
   6. Grafo: bloqueios entre as sub-issues, lidos da consulta da constante.
   7. Issues abertas por fase, e os relatos de usuário abertos.
4. Recalcule todo número na rodada. Nunca copie um número da versão anterior.
5. Acrescente uma linha no rodapé com a data e o resumo da rodada.
6. Atualize o rótulo do topo: `rodada vN · dd/mm/aaaa`.

## Passo 9 — Relatório e pergunta única

Escreva no chat, nesta ordem:

1. Site quebrado ou download apontando para arquivo que não existe, se houver. Vai no topo.
2. Tabela de merges: PR, issue, commit, sonda.
   - Uma linha por fase: `fase <mãe>: <k>/<n> na branch`, PR da fase.
3. Limpeza: uma linha, com o emulador.
4. Ações manuais: só as novas ou mudadas.
5. Quickwins e runs sugeridas.
6. Issues abertas por fase.
7. Link `file:///` da página da rodada.

Depois faça uma chamada de `AskUserQuestion`. O limite é de 4 perguntas por chamada e de 2 a 4 opções
por pergunta. Use estas quatro perguntas de múltipla escolha:

1. Branches órfãs a apagar. Cada opção mostra o último commit e o estado do PR.
2. Ações manuais sem prova que o dono já fez.
3. Quickwins a abrir. Agrupe uma onda inteira numa opção só.
4. Runs grandes a abrir e merges que pedem ok. Inclua a opção "nenhuma agora".
   - Cada opção de run nomeia a fase e a prioridade da issue. As opções seguem a ordem do passo 7.
   - PR com mudança visual entra como "mergear #N (capturas no PR)".
   - PR que publica o site entra como "mergear #N e publicar o site".
   - PR de fase verde no 2.5 entra como "mergear fase <mãe> na main".
   - Versão pendente entra como "publicar a versão X".

Com mais de 4 itens numa pergunta, agrupe os itens. Nunca divida a pergunta em duas chamadas.

Depois da resposta:

1. Apague as órfãs escolhidas.
2. As órfãs mantidas vão para a constante "Branches órfãs que o dono mandou manter". A mudança sai em PR.
3. Faça os merges e a publicação autorizados (passos 2.4 e 3) e tire da página da rodada as ações feitas.
4. Abra as runs escolhidas com o comando do passo 7.
