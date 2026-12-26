// The floating panel: one entry per state in window.TELAS, plus tap (shrink/open) and drag (move/close).
(() => {
  // Copied from hol/idiomas/{en,ru}.json, except the keys listed in textos-novos.md.
  const T = {
    en: {
      higher: 'Higher', lower: 'Lower', skip: 'Skip', duvida: '{lado}?',
      todasAcima: 'All {n} possible cards are higher.', todasAbaixo: 'All {n} possible cards are lower.',
      parte: '{a} of {n} possible cards are higher.', usarPulo: 'Use a skip: you have {n}.', arriscar: 'No skips: risk {lado}.',
      procurando: 'Finding the game', abra: 'Open Higher or Lower.',
      parou: 'Reading stopped', parouFrase: 'Android ended the screen capture.', recomecar: 'Start again',
      boa: 'What a run!', falta: '{n} short of your record.', sequencia: 'Streak', pontos: 'Points', recorde: 'Record',
      estatisticas: 'Your stats', selo: 'experimental', abrir: 'Open panel', milhar: ',',
    },
    ru: {
      higher: 'Выше', lower: 'Ниже', skip: 'Skip', duvida: '{lado}?',
      todasAcima: 'Все возможные карты ({n}) выше.', todasAbaixo: 'Все возможные карты ({n}) ниже.',
      parte: 'Возможные карты: выше {a} из {n}.', usarPulo: 'Используй Skip: у тебя их {n}.', arriscar: 'Нет Skip: рискни — {lado}.',
      procurando: 'Ищу игру', abra: 'Открой Higher or Lower.',
      parou: 'Чтение остановлено', parouFrase: 'Android прекратил захват экрана.', recomecar: 'Начать заново',
      boa: 'Отличный забег!', falta: 'До рекорда не хватило: {n}.', sequencia: 'Серия', pontos: 'Очки', recorde: 'Рекорд',
      estatisticas: 'Твоя статистика', selo: 'эксперимент', abrir: 'Открыть панель', milhar: '\u00a0',
    },
  };
  const f = (s, v) => s.replace(/\{(\w+)\}/g, (_, k) => v[k]);
  const svg = (corpo, extra = '') => `<svg viewBox="0 0 64 64" aria-hidden="true" fill="currentColor"${extra}>${corpo}</svg>`;
  const SETA = '<path d="M32 8 56 34H42v22H22V34H8z" stroke="currentColor" stroke-width="7" stroke-linejoin="round"/>';
  const ICONE = {
    cima: svg(SETA), baixo: svg(SETA, ' style="transform:scaleY(-1)"'),
    pular: svg('<path d="M8 14 30 32 8 50M32 14 54 32 32 50" fill="none" stroke="currentColor" stroke-width="9" stroke-linecap="round" stroke-linejoin="round"/>'),
    parar: svg('<rect x="14" y="14" width="36" height="36" rx="8"/>'),
    estrela: svg('<path d="M32 4l8 18 20 2-15 14 4 20-17-10-17 10 4-20L4 24l20-2z" fill="#ffc23c"/>'),
    ir: svg('<path d="M22 12 44 32 22 52" fill="none" stroke="currentColor" stroke-width="9" stroke-linecap="round" stroke-linejoin="round"/>'),
    x: svg('<path d="M14 14 50 50M50 14 14 50" stroke="#fff" stroke-width="9" stroke-linecap="round"/>'),
  };
  const COR = { verde: ['#0a8045', '#fff'], azul: ['#2459d6', '#fff'], amarelo: ['#ffc23c', '#3a2600'], lilas: ['#e7e2f5', '#231942'], fim: ['#6b2be0', '#fff'] };

  const cartao = (cor, classe, topo, folha) =>
    `<div class="cartao ${classe}" style="--fundo:${COR[cor][0]};--sobre:${COR[cor][1]}"><div class="topo">${topo}</div><div class="folha">${folha}</div></div>`;
  const resposta = (icone, palavra, pct = '') => `<div class="resposta">${icone}<h1 class="palavra">${palavra}</h1>${pct}</div>`;
  const frase = (...linhas) => `<div class="frase">${linhas.map(l => `<p>${l}</p>`).join('')}</div>`;
  const selo = t => `<span class="selo">${t.selo}</span>`;
  const conselho = (cor, icone, palavra, linhas, t, pct) =>
    cartao(cor, '', resposta(icone, palavra, pct) + frase(...linhas), discos() + selo(t));
  const pct = `<span class="pct">${ICONE.cima}62%</span>`;                    // 23 of 37

  const CARTOES = {
    higher: t => conselho('verde', ICONE.cima, t.higher, [f(t.todasAcima, { n: 37 })], t),
    lower: t => conselho('azul', ICONE.baixo, t.lower, [f(t.todasAbaixo, { n: 21 })], t),
    skip: t => conselho('amarelo', ICONE.pular, t.skip, [f(t.parte, { a: 23, n: 37 }), f(t.usarPulo, { n: 2 })], t, pct),
    risk: t => conselho('amarelo', ICONE.cima, f(t.duvida, { lado: t.higher }), [f(t.parte, { a: 23, n: 37 }), f(t.arriscar, { lado: t.higher })], t, pct),
    waiting: t => cartao('lilas', 'media', resposta('<span class="pontos"><i></i><i></i><i></i></span>', t.procurando) + frase(t.abra),
      '<span class="disco vazio"></span>'.repeat(3) + selo(t)),
    stopped: t => cartao('lilas', 'media parado', resposta(ICONE.parar, t.parou) + frase(t.parouFrase),
      `<button class="acao">${t.recomecar}</button>${selo(t)}`),
    'run-over': t => cartao('fim', 'media fim', resposta(ICONE.estrela, t.boa) + `<div class="frase"><p>${f(t.falta, { n: 17 })}</p>${selo(t)}</div>`,
      `<div class="numeros"><b>64</b><span>${t.sequencia}</span><b>1${t.milhar}240</b><span>${t.pontos}</span><b>81</b><span>${t.recorde}</span></div>` +
      `<button class="atalho">${t.estatisticas}${ICONE.ir}</button>`),
  };
  const RODADAS = {
    higher: { atual: 58 }, lower: { atual: 91 }, skip: { atual: 74 }, risk: { atual: 74, pulos: 0 },
    waiting: { tipo: 'inicio' }, stopped: { atual: 74 },
    'run-over': { tipo: 'fim', atual: 77, pontos: '1,240', sequencia: 64, pulos: 0 },
  };
  const PONTO = (cor, t) => `<div class="ponto" role="button" aria-label="${t.abrir}" style="--fundo:${COR[cor][0]}"><i></i></div>`;
  const CORES_PONTO = { higher: 'verde', lower: 'azul', skip: 'amarelo', risk: 'amarelo', waiting: 'lilas', stopped: 'lilas', 'run-over': 'fim' };

  /** Puts the panel over the screen in `raiz`. Returns handles to shrink and move it. */
  function painel(raiz, idioma, estado) {
    const dp = ZONA.dp;
    raiz.style.setProperty('--largura', raiz.style.width);
    raiz.classList.toggle('estreito', raiz.offsetWidth < 390 * dp);            // 360 dp phones: tighter card
    raiz.insertAdjacentHTML('beforeend', `<div class="zona"><div class="painel" tabindex="0"></div></div><div class="alvo">${ICONE.x}</div>`);
    const zona = raiz.querySelector('.zona'), el = raiz.querySelector('.painel'), alvo = raiz.querySelector('.alvo');
    let aberto = true, x = 0, y = 0, escolhidoX = 0, escolhidoY = 0, inicio = null, arrastou = false;
    const desenhar = () => { el.innerHTML = aberto ? CARTOES[estado](T[idioma]) : PONTO(CORES_PONTO[estado], T[idioma]); ajustar(escolhidoX, escolhidoY); };
    const escala = () => raiz.getBoundingClientRect().width / raiz.offsetWidth;    // the frame page scales the phone
    const ajustar = (nx, ny) => {                                                 // keeps the panel on screen
      const s = escala(), r = el.getBoundingClientRect(), tela = raiz.getBoundingClientRect();
      const dx = Math.min(Math.max(nx - x, (tela.left - r.left) / s), (tela.right - r.right) / s);
      const dy = Math.min(Math.max(ny - y, (tela.top - r.top) / s), (tela.bottom - r.bottom) / s);
      x += dx; y += dy;
      el.style.transform = `translate(${x}px, ${y}px)`;
    };
    const mover = (nx, ny) => { ajustar(nx, ny); escolhidoX = x; escolhidoY = y; };   // only a move changes the chosen spot
    const noAlvo = e => {
      const a = alvo.getBoundingClientRect();
      return Math.hypot(e.clientX - a.x - a.width / 2, e.clientY - a.y - a.height / 2) < 56 * dp * escala();
    };
    const alternar = () => { aberto = !aberto; desenhar(); };

    el.addEventListener('pointerdown', e => {
      if (e.target.closest('button')) return;                                  // buttons in the card keep their tap
      el.setPointerCapture(e.pointerId);
      inicio = { px: e.clientX, py: e.clientY, x, y };
      arrastou = false;
    });
    el.addEventListener('pointermove', e => {
      if (!inicio) return;
      const dx = (e.clientX - inicio.px) / escala(), dy = (e.clientY - inicio.py) / escala();
      if (!arrastou && Math.hypot(dx, dy) < 8 * dp) return;                    // below this it is a tap
      arrastou = true;
      raiz.classList.add('arrastando');
      mover(inicio.x + dx, inicio.y + dy);
      // The X sits under the start position: it counts only after the finger was outside it once.
      inicio.saiu ||= !noAlvo({ clientX: inicio.px, clientY: inicio.py }) || !noAlvo(e);
      alvo.classList.toggle('sobre', inicio.saiu && noAlvo(e));
    });
    el.addEventListener('pointerup', e => {
      if (!inicio) return;
      const fechar = arrastou && inicio.saiu && noAlvo(e);                     // measured while the X is still shown
      inicio = null;
      raiz.classList.remove('arrastando');
      if (!arrastou) alternar();
      else if (fechar) zona.remove();                                          // reading stops
    });
    el.addEventListener('pointercancel', () => { inicio = null; raiz.classList.remove('arrastando'); });
    el.addEventListener('keydown', e => { if (e.target === el && (e.key === 'Enter' || e.key === ' ')) { e.preventDefault(); alternar(); } });
    desenhar();
    return { alternar, mover, zona };
  }
  window.painel = painel;                                                      // the app screens reuse it

  window.TELAS = window.TELAS || {};
  const registrar = (id, titulo, estado, depois) => {
    TELAS[id] = {
      titulo, idiomas: ['en', 'ru'], prefixo: 'painel',
      montar(raiz, idioma) {
        raiz.innerHTML = rodada(RODADAS[estado]);
        const p = painel(raiz, idioma, estado);
        if (depois) depois(p, raiz, idioma);
      },
    };
  };
  registrar('higher', 'Higher', 'higher');
  registrar('lower', 'Lower', 'lower');
  registrar('skip', 'Skip', 'skip');
  registrar('risk', 'Higher? (no skips)', 'risk');
  registrar('waiting', 'Waiting for the game', 'waiting');
  registrar('stopped', 'Reading stopped', 'stopped');
  registrar('run-over', 'Run over', 'run-over');
  registrar('shrunk', 'Shrunk', 'higher', p => p.alternar());
  registrar('shrunk-colors', 'Shrunk: four colours', 'higher', (p, raiz, idioma) => {
    p.zona.innerHTML = `<div class="quatro">${['verde', 'azul', 'amarelo', 'lilas'].map(c => PONTO(c, T[idioma])).join('')}</div>`;
  });
  registrar('dragging', 'Dragging', 'higher', (p, raiz) => {
    raiz.classList.add('arrastando');
    p.mover(0, -270 * ZONA.dp * raiz.offsetWidth / 1080);
  });
})();
