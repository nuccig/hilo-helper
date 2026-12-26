// An invented round, drawn from scratch over the positions measured on a Pixel 7 (1080x2400, 2.625 px/dp).
window.ZONA = { dp: 2.625, topo: 1943, base: 2337, folga: 4, maximo: 142 };   // free strip for the card, device px

window.DICAS = [
  '<svg viewBox="0 0 24 24" aria-label="club"><path d="M3 3h18v9c0 5-4 8-9 10-5-2-9-5-9-10z" fill="#fff"/><path d="M12 3h9v9c0 5-4 8-9 10z" fill="#ff6fb1"/></svg>',
  '<svg viewBox="0 0 24 24" aria-label="nation"><path d="M2 5h20v5H2z" fill="#19c37d"/><path d="M2 10h20v4H2z" fill="#fff"/><path d="M2 14h20v5H2z" fill="#ffc23c"/></svg>',
  'ST',                                                                        // position
];
window.discos = () => DICAS.map(d => `<span class="disco">${d}</span>`).join('');

/** tipo: 'jogo' | 'inicio' (home screen, game not open) | 'fim' (end of run) */
window.rodada = ({ tipo = 'jogo', atual = 58, pulos = 2, pontos = '340', sequencia = 12 } = {}) => {
  const el = (classe, topo, html, estilo = '') => `<div class="${classe}" style="top:${topo}px;${estilo}">${html}</div>`;
  const sistema = `<div class="barra-status" style="position:absolute"><span>12:30</span><span>86%</span></div>`;
  if (tipo === 'inicio') {
    const apps = [1180, 1420, 1660].flatMap(y => [90, 338, 586, 834].map(x => el('app', y, '', `left:${x}px`))).join('');
    return `<div class="rodada">${sistema}${apps}<div class="gestos"></div></div>`;
  }
  const carta = `<div class="carta">
    <div class="geral">${atual}</div>
    <svg class="busto" viewBox="0 0 100 100"><circle cx="50" cy="32" r="24"/><path d="M5 100c0-28 20-40 45-40s45 12 45 40z"/></svg>
    <div class="nome">VALMOR</div>
    <div class="stats"><span>71 PAC</span><span>66 SHO</span><span>58 PAS</span><span>69 DRI</span><span>34 DEF</span><span>62 PHY</span></div>
  </div>`;
  const meio = {
    jogo: DICAS.map((d, i) => el('disco', [814, 987, 1160][i], d)).join('') +
      el('centro pergunta', 1596, 'WILL THE NEXT RATING BE HIGHER OR LOWER?') +
      el('botao', 1711, 'LOWER', 'left:32px') + el('botao', 1711, 'HIGHER', 'left:556px'),
    fim: el('centro titulo', 1540, 'RUN OVER') + el('botao largo', 1711, 'PLAY NEXT ROUND'),
  }[tipo];
  return `<div class="rodada">
    ${sistema}
    ${el('centro titulo', 182, 'HIGHER OR LOWER')}
    ${el('centro nivel', 276, 'Level 12 · 3,400 coins')}
    ${el('coluna rotulo', 400, 'CURRENT POINTS', 'left:270px')}${el('coluna numero', 450, pontos, 'left:270px')}
    ${el('coluna rotulo', 400, 'STREAK', 'left:810px')}${el('coluna numero', 450, sequencia, 'left:810px')}
    ${el('coluna numero', 521, pulos, 'left:540px')}${el('coluna rotulo', 590, 'SKIPS', 'left:540px')}
    ${carta}${meio}
    <div class="gestos"></div>
  </div>`;
};
