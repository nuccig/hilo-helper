// The app screens (English only). Each one is the panel's anatomy at full size: paint on top, white sheet below.
(() => {
  // Copied from hol/idiomas/en.json. Phrases that are new or changed for the phone are listed in textos-novos.md.
  const T = {
    versao: '1.4.0', selo: 'experimental', voltar: 'Back', avancar: 'Next', fechar: 'Close',
    guia: 'Setup guide', estat: 'Your stats', demo: 'Demo', novidades: "What's new",
  };
  const VERSAO = `HiLo Helper ${T.versao}`;
  const icone = (d, extra = '') => `<svg viewBox="0 0 64 64" aria-hidden="true" fill="none" stroke="currentColor" stroke-width="7" stroke-linecap="round" stroke-linejoin="round"${extra}><path d="${d}"/></svg>`;
  const SETA = 'M32 8 56 34H42v22H22V34H8z';
  const IR = icone('M24 14 42 32 24 50'), OK = icone('M12 34 26 48 52 18'), VOLTA = icone('M54 32H12M30 12 10 32 30 52');

  const bt = (texto, para = '', classe = '') => `<button class="a-bt ${classe}"${para && ` data-ir="${para}"`}>${texto}</button>`;

  /** Draws one app screen over the phone. `zona` keeps the strip of the floating panel free. */
  function tela(raiz, { titulo, volta = 'menu', cabeca = '', corpo, pe = '', classe = '' }) {
    raiz.insertAdjacentHTML('beforeend', `<div class="a-tela ${classe}">
      <div class="a-status"><span>12:30</span><span>86%</span></div>
      <header class="a-cabeca">${titulo ? `<div class="a-barra"><button class="a-voltar" data-ir="${volta}" aria-label="${T.voltar}">${VOLTA}</button>${titulo.trim() && `<h1>${titulo}</h1>`}</div>` : ''}${cabeca}</header>
      <main class="a-folha">${corpo}</main>
      ${pe && `<footer class="a-pe">${pe}</footer>`}
      <div class="a-gestos"></div>
    </div>`);
    ligar(raiz.lastElementChild);
  }
  const ligar = el => el.addEventListener('click', e => {
    const alvo = e.target.closest('[data-ir]');
    if (alvo) location.hash = alvo.dataset.ir;
  });

  const registrar = (id, titulo, montar) => { TELAS[id] = { titulo, idiomas: ['en'], montar }; };

  // ---- first run ----
  const permissao = (titulo, motivo, botao) => `<li><div><h2>${titulo}</h2><p>${motivo}</p></div>${botao}</li>`;
  registrar('first-run', 'First run', raiz => tela(raiz, {
    cabeca: `<span class="selo">${T.selo}</span>
      <h1 class="a-grande">Higher or lower? HiLo Helper tells you which is likely.</h1>
      <p>It never taps the game and never saves your screen.</p>`,
    corpo: `<ul class="a-permissoes">
        ${permissao('Display over other apps', 'So the panel can sit on top of the game.', `<span class="a-feito">${OK}Allowed</span>`)}
        ${permissao('Notifications', 'So you can stop the reading from the notification.', bt('Allow'))}
        ${permissao('Screen capture', 'So the app can read the clues. Android asks every time you start.', bt('See how', 'guide-start', 'contorno'))}
      </ul>
      <div class="a-baixando"><p><b>Downloading the cards…</b><span>31 of 50 MB</span></p><i><i style="width:62%"></i></i></div>`,
  }));

  // ---- menu ----
  const linha = (texto, para = '', valor = IR) => `<button class="a-linha"${para && ` data-ir="${para}"`}><span>${texto}</span><span>${valor}</span></button>`;
  registrar('menu', 'Menu', raiz => tela(raiz, {
    cabeca: `<span class="selo">${T.selo}</span>
      <h1 class="a-nome">HiLo Helper</h1>
      <p>It never taps the game and never saves your screen.</p>
      ${bt('Start reading', 'higher', 'a-comecar')}`,
    corpo: `<nav>
        ${linha(T.estat, 'stats')}${linha(T.guia, 'guide-start')}${linha(T.demo, 'demo')}${linha(T.novidades, 'whats-new')}
        ${linha('Language', '', 'English')}${linha('Update cards')}${linha('Check for app updates')}
        <div class="a-rodape">${bt('Buy me a coffee', '', 'texto')}<span>${VERSAO}</span></div>
      </nav>`,
    pe: bt('Tell me what broke', '', 'alerta'),
  }));

  // ---- guide ----
  const passo = (n, volta, avanca, rotulo = T.avancar) =>
    `${bt(T.voltar, volta, 'contorno')}<span class="a-passos" aria-label="Step ${n} of 3">${[1, 2, 3].map(i => `<i${i === n ? ' class="atual"' : ''}></i>`).join('')}</span>${bt(rotulo, avanca)}`;

  registrar('guide-start', 'Guide 1: start', raiz => {
    tela(raiz, {
      titulo: T.guia, classe: 'a-comeco',
      cabeca: '<p class="a-grande">How to start</p>',
      corpo: `<ol class="a-ordem">
          <li><h2>Tap Start reading.</h2><span class="a-mini-bt">Start reading</span></li>
          <li><h2>Android asks what to share. Pick the entire screen, not a single app.</h2>
            <div class="a-escolha"><span>A single app</span><span class="marcado"><i></i>Entire screen</span></div></li>
          <li class="a-lado"><div><h2>Open Higher or Lower.</h2><p>The panel shows up at the bottom, under the game's buttons.</p></div>
            <div class="a-mini" data-desenho aria-hidden="true">${rodada()}<b></b></div></li>
        </ol>`,
      pe: passo(1, 'menu', 'guide-colors'),
    });
  });

  const cor = (classe, seta, palavra, texto) =>
    `<li class="${classe}">${seta}<div><h2>${palavra}</h2><p>${texto}</p></div></li>`;
  registrar('guide-colors', 'Guide 2: colors', raiz => tela(raiz, {
    titulo: T.guia, volta: 'menu',
    cabeca: `<p class="a-grande">Now just play</p>
      <p>Open Higher or Lower on your phone. The color of the panel tells you what to do:</p>`,
    corpo: `<ul class="a-cores">
        ${cor('verde', icone(SETA), 'Higher', 'Tap Higher.')}
        ${cor('azul', icone(SETA, ' style="transform:scaleY(-1)"'), 'Lower', 'Tap Lower.')}
        ${cor('amarelo', icone('M8 14 30 32 8 50M32 14 54 32 32 50'), 'Skip', 'The cards are split. Use a skip if you have one.')}
      </ul>
      <p class="a-nota">Green and blue only show up when every possible card is on the same side. On yellow, the arrow and the percentage are the best guess for when you have no skips left.</p>
      ${bt('See the demo', 'demo', 'texto')}`,
    pe: passo(2, 'guide-start', 'guide-panel'),
  }));

  // The three gestures, above the real panel, which sits where it sits over the game.
  const gesto = (desenho, titulo, texto) => `<li><span class="a-gesto ${desenho}" aria-hidden="true"><i></i><b></b></span><div><h2>${titulo}</h2><p>${texto}</p></div></li>`;
  registrar('guide-panel', 'Guide 3: panel', raiz => {
    tela(raiz, {
      titulo: T.guia, classe: 'a-sobre-painel',
      cabeca: '<p class="a-grande">Move the panel</p>',
      corpo: `<ul class="a-gestos-lista">
          ${gesto('encolher', 'Tap to shrink', 'It becomes a dot with the color. Tap the dot to open it.')}
          ${gesto('mover', 'Drag to move', 'Put it wherever it is out of your way.')}
          ${gesto('parar', 'Drag to the X to stop', 'The X shows up while you drag.')}
        </ul>
        <p class="a-nota">Try it on the panel below.</p>`,
      pe: passo(3, 'guide-colors', 'higher', 'Start playing'),
    });
    painel(raiz, 'en', 'higher');
  });

  // ---- stats ----
  // Eight made-up runs, the whole history: the nine numbers come from them, as resumir() in hol/estatisticas.py does.
  const RUNS = [  // when, streak, points, minutes, risks won, skips, closest call %
    ['12/24 21:14', 64, 1240, 11, 2, 3, 58], ['12/24 20:51', 12, 180, 3, 0, 1, 66],
    ['12/23 22:03', 81, 1720, 14, 3, 3, 54], ['12/23 21:40', 27, 450, 5, 1, 2, 61],
    ['12/22 19:18', 52, 980, 9, 1, 3, 57], ['12/21 23:02', 8, 100, 2, 0, 0, 71],
    ['12/21 22:47', 33, 560, 6, 1, 2, 63], ['12/20 18:30', 19, 290, 4, 0, 1, 68],
  ];
  const soma = i => RUNS.reduce((s, r) => s + r[i], 0);
  const milhar = n => n.toLocaleString('en-US');
  const duracao = m => m < 60 ? `${m} min` : `${Math.floor(m / 60)} h ${String(m % 60).padStart(2, '0')}`;
  const numero = (chave, valor, nome, classe = '') => `<div class="${classe}"><dd data-k="${chave}">${valor}</dd><dt>${nome}</dt></div>`;
  registrar('stats', T.estat, raiz => tela(raiz, {
    titulo: T.estat, classe: 'a-estat',
    cabeca: `<dl class="a-numeros">
        ${numero('runs', RUNS.length, 'Runs')}${numero('pontos', milhar(soma(2)), 'Total points')}${numero('tempo', duracao(soma(3)), 'Time played')}
        ${numero('media', (soma(1) / RUNS.length).toFixed(1), 'Average streak')}${numero('melhor', Math.max(...RUNS.map(r => r[1])), 'Best with the app')}${numero('por_run', milhar(Math.round(soma(2) / RUNS.length)), 'Points per run')}
        ${numero('certezas', milhar(soma(1) - soma(4)), 'Sure calls')}${numero('riscos', soma(4), 'Risks won')}${numero('pulos', soma(5), 'Skips used')}
      </dl>`,
    corpo: `<p class="a-destaque">Runs of 50 or more: ${RUNS.filter(r => r[1] >= 50).length} of ${RUNS.length}<br>Closest call: right at ${Math.min(...RUNS.map(r => r[6]))}%.</p>
      <table class="a-tabela"><caption>Latest runs</caption>
        <thead><tr><th>When</th><th>Streak</th><th>Points</th><th>Time</th></tr></thead>
        <tbody>${RUNS.map(r => `<tr><td>${r[0]}</td><td>${r[1]}</td><td>${milhar(r[2])}</td><td>${duracao(r[3])}</td></tr>`).join('')}</tbody>
      </table>`,
  }));

  // ---- demo: the invented round, the panel in its place and the explanation above the card ----
  const PASSOS = [  // panel state, question, index of the stat on the card, its value, title, text
    ['higher', 'PHY', 5, 31, 'Green means Higher', 'The question asks about PHY and the current card has a low number. The circles on the right are clues about the next card. Every card that matches them has more PHY.'],
    ['lower', 'PAC', 0, 96, 'Blue means Lower', "Now the question is about PAC and the current card is very fast. Compare the clues in the panel with the circles here: if they differ, don't trust the answer."],
    ['skip', 'PAS', 2, 68, 'Yellow means Skip', 'Here some of the matching cards are higher and some are lower. Use a skip if you have one. If not, the arrow and the percentage show the better side.'],
  ];
  function demo(raiz, i) {
    const [estado, stat, coluna, valor, titulo, texto] = PASSOS[i];
    raiz.innerHTML = rodada();
    raiz.querySelector('.pergunta').textContent = `WILL THE NEXT ${stat} BE HIGHER OR LOWER?`;
    const celula = raiz.querySelectorAll('.stats span')[coluna];
    celula.textContent = `${valor} ${stat}`;
    celula.className = 'a-pedido';
    painel(raiz, 'en', estado);
    raiz.insertAdjacentHTML('beforeend', `<section class="a-explica" aria-live="polite">
      <h1>${titulo}</h1><p>${texto}</p><p class="a-aviso">Made-up rounds. Nothing here is saved.</p>
      <div>${bt('Close demo', 'menu', 'texto')}<button class="a-bt contorno" data-passo="-1"${i ? '' : ' disabled'}>${T.voltar}</button><button class="a-bt" data-passo="1">${i < 2 ? T.avancar : 'Finish'}</button></div>
    </section>`);
    const caixa = raiz.lastElementChild;
    ligar(caixa);
    caixa.addEventListener('click', e => {
      const passo = +e.target.closest('[data-passo]')?.dataset.passo;
      if (!passo) return;
      if (i + passo >= PASSOS.length) location.hash = 'menu';
      else demo(raiz, i + passo);
    });
  }
  registrar('demo', T.demo, raiz => demo(raiz, 0));

  // ---- what's new ----
  registrar('whats-new', T.novidades, raiz => tela(raiz, {
    titulo: ' ', classe: 'a-novo',
    cabeca: `<p class="a-grande">What's new in&nbsp;${T.versao}</p>`,
    corpo: `<ul class="a-mudancas">
        <li>HiLo Helper now runs on Android, as an experiment.</li>
        <li>The panel floats over the game. Drag it out of your way.</li>
        <li>Tap the panel to shrink it to a dot.</li>
        <li>Your stats are saved on the phone.</li>
      </ul>`,
    pe: `${bt('All changes', '', 'contorno')}${bt(T.fechar, 'menu')}`,
  }));
})();
