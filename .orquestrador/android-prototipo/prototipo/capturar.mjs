// Captures every state at 1080x2400, measures the panel and tests the gestures. Exit != 0 on failure.
// Self-check of a measure (must exit != 0, writes nothing): node capturar.mjs --quebrar=zona|corte|contraste|toque|gesto|png|fonte|botao|demo|totais|termos|navegacao
import { spawn } from 'node:child_process';
import { existsSync, mkdirSync, mkdtempSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';

const aqui = fileURLToPath(new URL('.', import.meta.url));
const saida = join(aqui, '..', 'capturas');
const pagina = pathToFileURL(join(aqui, 'index.html')).href;
const CHROME = process.env.CHROME || 'C:/Program Files/Google/Chrome/Application/chrome.exe';
const DP = 2.625, LARGURAS = { 412: 1080, 360: 945 };                  // dp -> device px
const quebrar = (process.argv.find(a => a.startsWith('--quebrar=')) || '').split('=')[1];
const QUEBRAS = {                                                       // CSS injected to prove each measure
  zona: '.painel { top: -60px }',
  corte: '.frase p { white-space: nowrap; font-size: 90px }',
  contraste: '.cartao .frase p { color: #8a8a8a }',
  toque: '.ponto { width: 100px; height: 100px }',
  gesto: '.alvo { display: none !important }',
  fonte: '.palavra { font-family: serif !important }',
  png: '',
  botao: '.a-voltar { height: 30px }',
  demo: '.a-explica { top: 1500px !important }',
  totais: '.a-tabela tbody tr:last-child { display: none }',
  termos: '',
  navegacao: '.a-bt { pointer-events: none }',
};
if (quebrar !== undefined && !(quebrar in QUEBRAS)) throw new Error('unknown --quebrar=' + quebrar);

const esperar = ms => new Promise(r => setTimeout(r, ms));
const falhas = [];
const falhar = (onde, o) => falhas.push(`${onde}: ${o}`);

const perfil = mkdtempSync(join(tmpdir(), 'hilo-proto-'));
const chrome = spawn(CHROME, ['--headless=new', '--remote-debugging-port=0', `--user-data-dir=${perfil}`,
  '--no-first-run', '--no-default-browser-check', '--hide-scrollbars', '--force-color-profile=srgb', 'about:blank'], { stdio: 'ignore' });
const prazo = setTimeout(() => { console.error('timeout'); chrome.kill(); process.exit(2); }, 90_000);

let ws, sessao, n = 0;
const pendentes = new Map();
function cdp(method, params = {}) {
  return new Promise((ok, erro) => {
    pendentes.set(++n, { ok, erro, method });
    ws.send(JSON.stringify({ id: n, method, params, sessionId: sessao }));
  });
}
async function avaliar(fn, ...args) {
  const r = await cdp('Runtime.evaluate', { expression: `(${fn})(...${JSON.stringify(args)})`, returnByValue: true, awaitPromise: true });
  if (r.exceptionDetails) throw new Error(r.exceptionDetails.exception?.description || r.exceptionDetails.text);
  return r.result.value;
}

async function conectar() {
  const arquivo = join(perfil, 'DevToolsActivePort');
  for (let i = 0; !existsSync(arquivo) || !readFileSync(arquivo, 'utf8').includes('\n'); i++) {
    if (i > 200) throw new Error('Chrome did not start');
    await esperar(50);
  }
  const [porta, caminho] = readFileSync(arquivo, 'utf8').split('\n');
  ws = new WebSocket(`ws://127.0.0.1:${porta}${caminho}`);
  await new Promise((ok, erro) => { ws.onopen = ok; ws.onerror = erro; });
  ws.onmessage = ({ data }) => {
    const m = JSON.parse(data), p = pendentes.get(m.id);
    if (!p) return;
    pendentes.delete(m.id);
    m.error ? p.erro(new Error(`${p.method}: ${m.error.message}`)) : p.ok(m.result);
  };
  const { targetId } = await cdp('Target.createTarget', { url: 'about:blank' });
  sessao = (await cdp('Target.attachToTarget', { targetId, flatten: true })).sessionId;
  for (const d of ['Page', 'DOM', 'CSS']) await cdp(d + '.enable');
  await cdp('Emulation.setEmulatedMedia', { features: [{ name: 'prefers-reduced-motion', value: 'reduce' }] });
  await cdp('Emulation.setTouchEmulationEnabled', { enabled: true });
}

const tamanho = largura => cdp('Emulation.setDeviceMetricsOverride',
  { width: largura, height: Math.round(largura * 2400 / 1080), deviceScaleFactor: 1, mobile: false });

async function abrir(id, idioma, moldura = false) {
  const url = `${pagina}?${moldura ? '' : 'nu&'}lang=${idioma}#${id}`;
  await cdp('Page.navigate', { url: 'about:blank' });
  await cdp('Page.navigate', { url });
  for (let i = 0; !(await avaliar(u => window.PRONTO === u, url).catch(() => false)); i++) {
    if (i > 200) throw new Error('page not ready: ' + url);
    await esperar(20);
  }
  if (quebrar) await avaliar(css => document.head.insertAdjacentHTML('beforeend', `<style>${css}</style>`), QUEBRAS[quebrar]);
  await avaliar(() => new Promise(ok => requestAnimationFrame(() => requestAnimationFrame(ok))));   // painted, so CDP sees the real fonts
}

// Runs inside the page: every visible text must be whole, on screen and readable.
function medirTextos() {
  const problemas = [], fone = document.getElementById('fone'), tela = fone.getBoundingClientRect(), doCartao = [];
  const rgb = s => s.match(/[\d.]+/g).map(Number);
  const lum = c => c.slice(0, 3).map(v => (v /= 255) <= 0.04045 ? v / 12.92 : ((v + 0.055) / 1.055) ** 2.4)
    .reduce((s, v, i) => s + v * [0.2126, 0.7152, 0.0722][i], 0);
  const fora = (r, c) => r.left < c.left - 1 || r.right > c.right + 1 || r.top < c.top - 1 || r.bottom > c.bottom + 1;
  const nos = document.createTreeWalker(fone, NodeFilter.SHOW_TEXT);
  for (let no; (no = nos.nextNode());) {
    const texto = no.textContent.trim(), el = no.parentElement;
    if (!texto || el.closest('[data-desenho]') || el.closest('svg') && !el.closest('.disco') || !el.checkVisibility()) continue;
    const faixa = document.createRange();
    faixa.selectNodeContents(no);
    const caixas = [...faixa.getClientRects()], limites = [tela];
    let fundo = null;
    for (let a = el; a && a !== document.body; a = a.parentElement) {
      const s = getComputedStyle(a);
      if (a !== fone && (s.overflowX !== 'visible' || a.matches('.cartao, .botao, .carta, button'))) limites.push(a.getBoundingClientRect());
      if (!fundo) {
        const c = rgb(s.backgroundColor);
        if (s.backgroundImage !== 'none' || +s.opacity < 1) problemas.push(`contrast not measurable (image or opacity): "${texto}"`);
        if (c.length === 3 || c[3] === 1) fundo = c;
      }
    }
    if (caixas.some(r => limites.some(c => fora(r, c)))) problemas.push(`text cut or off screen: "${texto}"`);
    if (el.scrollWidth > el.clientWidth + 1 && el.clientWidth) problemas.push(`text wider than its box: "${texto}"`);
    const [l1, l2] = [lum(rgb(getComputedStyle(el).color)), lum(fundo || [255, 255, 255])].sort((a, b) => b - a);
    const razao = (l1 + 0.05) / (l2 + 0.05);
    if (razao < 4.5) problemas.push(`contrast ${razao.toFixed(2)} < 4.5: "${texto}"`);
    if (el.closest('.cartao')) doCartao.push(...caixas.map(r => ({ r, texto, el })));
  }
  for (const [i, a] of doCartao.entries()) for (const b of doCartao.slice(i + 1)) {
    if (a.el !== b.el && Math.min(a.r.right, b.r.right) - Math.max(a.r.left, b.r.left) > 2 &&
        Math.min(a.r.bottom, b.r.bottom) - Math.max(a.r.top, b.r.top) > 6) problemas.push(`texts overlap: "${a.texto}" / "${b.texto}"`);
  }
  return problemas;
}

// The app screens: touch targets, phone wording, what the panel and the demo sheet leave free, and the stats adding up.
function medirTelas() {
  const problemas = [], dp = ZONA.dp, fone = document.getElementById('fone');
  for (const b of fone.querySelectorAll('.a-tela button, .a-explica button')) {
    const r = b.getBoundingClientRect();
    if (Math.min(r.width, r.height) < 48 * dp - 0.5) problemas.push(`touch target ${(r.width / dp).toFixed(1)}x${(r.height / dp).toFixed(1)} dp < 48: "${b.textContent || b.ariaLabel}"`);
  }
  const termo = fone.textContent.match(/\b(PC|computer|window|mouse|click|mirror\w*|AirMirror|scrcpy)\b/i);
  if (termo) problemas.push(`PC wording: "${termo[0]}"`);
  const caixa = fone.querySelector('.a-explica')?.getBoundingClientRect();
  if (caixa) for (const el of fone.querySelectorAll('.rodada .botao, .zona .cartao')) {
    if (caixa.bottom > el.getBoundingClientRect().top) problemas.push(`demo explanation covers ${el.className}`);
  }
  const cartao = fone.querySelector('.zona .cartao')?.getBoundingClientRect();
  if (cartao) for (const b of fone.querySelectorAll('.a-tela button')) {
    if (b.getBoundingClientRect().bottom > cartao.top) problemas.push(`panel covers a button: "${b.textContent || b.ariaLabel}"`);
  }
  if (fone.querySelector('.a-tabela')) {
    const linhas = [...fone.querySelectorAll('.a-tabela tbody tr')].filter(l => l.checkVisibility()).map(l => [...l.cells].map(c => c.textContent));
    const col = i => linhas.map(l => +l[i].replace(/\D/g, ''));
    const total = v => v.reduce((a, b) => a + b, 0), min = total(col(3));
    const esperado = { runs: linhas.length, pontos: total(col(2)).toLocaleString('en-US'), melhor: Math.max(...col(1)),
      media: (total(col(1)) / linhas.length).toFixed(1), por_run: Math.round(total(col(2)) / linhas.length).toLocaleString('en-US'),
      tempo: min < 60 ? `${min} min` : `${Math.floor(min / 60)} h ${String(min % 60).padStart(2, '0')}` };
    const n = k => +fone.querySelector(`[data-k="${k}"]`).textContent.replace(/\D/g, '');
    if (n('certezas') + n('riscos') !== total(col(1))) problemas.push('stats: sure calls + risks won differ from the streaks in the table');
    for (const [k, v] of Object.entries(esperado)) {
      const visto = fone.querySelector(`[data-k="${k}"]`).textContent;
      if (visto !== String(v)) problemas.push(`stats ${k}: shows ${visto}, table gives ${v}`);
    }
  }
  return problemas;
}

const retangulo = seletor => avaliar(s => document.querySelector(s)?.getBoundingClientRect().toJSON() ?? null, seletor);
const visivel = seletor => avaliar(s => !!document.querySelector(s)?.checkVisibility(), seletor);
const centro = r => ({ x: r.x + r.width / 2, y: r.y + r.height / 2 });
const toque = (type, p) => cdp('Input.dispatchTouchEvent', { type, touchPoints: p ? [p] : [] });
const tocar = async p => { await toque('touchStart', p); await toque('touchEnd'); };
async function arrastar(de, ate, antesDeSoltar) {
  await toque('touchStart', de);
  for (let i = 1; i <= 8; i++) await toque('touchMove', { x: de.x + (ate.x - de.x) * i / 8, y: de.y + (ate.y - de.y) * i / 8 });
  if (antesDeSoltar) await antesDeSoltar();
  await toque('touchEnd');
  await esperar(50);
}

// Guide and demo buttons move through the page.
async function navegacao() {
  await tamanho(LARGURAS[360]);
  const passos = [['guide-start', ['.a-pe .a-bt:last-child', '#guide-colors'], ['.a-pe .a-bt:last-child', '#guide-panel'], ['.a-pe .a-bt:first-child', '#guide-colors']],
    ['demo', ['[data-passo="1"]', 'Blue means Lower'], ['[data-passo="1"]', 'Yellow means Skip'], ['[data-passo="-1"]', 'Blue means Lower'], ['.a-explica .texto', '#menu']]];
  for (const [id, ...toques] of passos) {
    await abrir(id, 'en');
    for (const [seletor, esperado] of toques) {
      const r = await retangulo(seletor);
      if (r) await tocar(centro(r));
      await esperar(100);
      const visto = await avaliar(() => [location.hash, document.querySelector('.a-explica h1')?.textContent]);
      if (!visto.includes(esperado)) { falhar('navigation', `${id}: ${seletor} did not reach ${esperado}`); break; }
      for (const p of new Set([...await avaliar(medirTextos), ...await avaliar(medirTelas)])) falhar(`${id} after ${seletor}`, p);
    }
  }
}

async function gestos(moldura) {
  await (moldura ? cdp('Emulation.setDeviceMetricsOverride', { width: 1440, height: 900, deviceScaleFactor: 1, mobile: false }) : tamanho(LARGURAS[412]));
  const exigir = (ok, o) => { if (!ok) falhar(moldura ? 'gestures (framed page)' : 'gestures', o); return ok; };

  // Where the X shows up during a drag.
  const centroDoX = () => avaliar(() => {
    const f = document.getElementById('fone');
    f.classList.add('arrastando');
    const r = document.querySelector('.alvo').getBoundingClientRect();
    f.classList.remove('arrastando');
    return { x: r.x + r.width / 2, y: r.y + r.height / 2 };
  });
  const cartaoInicial = async () => { await abrir('higher', 'en', moldura); return retangulo('.cartao'); };
  const dpNaPagina = async () => DP * (await retangulo('.fone')).height / 2400;

  // A short drag, from anywhere on the card, up or down, only moves the panel.
  for (const [onde, fx, fy] of [['centre', .5, .5], ['top', .5, .05], ['left side', .03, .5], ['right side', .97, .5]]) {
    for (const sentido of [1, -1]) {
      const c = await cartaoInicial(), dy = sentido * 30 * await dpNaPagina();
      const de = { x: c.x + c.width * fx, y: c.y + c.height * fy };
      await arrastar(de, { x: de.x, y: de.y + dy });
      const q = await retangulo('.cartao');
      exigir(q && Math.abs(q.y - c.y - dy) < 5, `short drag ${sentido > 0 ? 'down' : 'up'} from the ${onde} did not just move the panel`);
    }
  }

  // Dragging the panel away and putting it back keeps it.
  const volta100 = centro(await cartaoInicial());
  await arrastar(volta100, { x: volta100.x, y: volta100.y - 100 * await dpNaPagina() }, () => toque('touchMove', volta100));
  exigir(await visivel('.cartao'), 'putting the panel back where it started removed it');

  // Straight from the start position onto the X stops the reading.
  const reto = centro(await cartaoInicial());
  await arrastar(reto, await centroDoX());
  exigir(!(await visivel('.painel')), 'drag from the start position onto the X did not remove the panel');

  // A dot parked on the side goes back there after the card is opened and shrunk again.
  await abrir('higher', 'en', moldura);
  const fone = await retangulo('.fone');
  await tocar(centro(await retangulo('.cartao')));
  const ponto = centro(await retangulo('.ponto'));
  await arrastar(ponto, { x: fone.x + fone.width / 10, y: ponto.y });
  const parado = await retangulo('.ponto');
  await tocar(centro(parado));
  const aberto = await retangulo('.cartao');
  if (exigir(aberto && aberto.left >= fone.left - 1 && aberto.right <= fone.right + 1, 'card opened from a parked dot is not on screen')) {
    await tocar(centro(aberto));
    const volta = await retangulo('.ponto');
    exigir(volta && Math.abs(volta.x - parado.x) < 2 && Math.abs(volta.y - parado.y) < 2, 'parked dot moved after open and shrink');
  }

  await abrir('higher', 'en', moldura);
  await tocar(centro(await retangulo('.cartao')));
  if (!exigir(await visivel('.ponto') && !(await visivel('.cartao')), 'tap did not shrink the panel')) return;
  await tocar(centro(await retangulo('.ponto')));
  if (!exigir(await visivel('.cartao'), 'second tap did not open the panel')) return;
  exigir(!(await visivel('.alvo')), 'X target visible before the drag');
  const antes = await retangulo('.cartao'), de = centro(antes);
  const sobe = Math.round((await retangulo('.fone')).height / 4);
  await arrastar(de, { x: de.x, y: de.y - sobe }, async () => exigir(await visivel('.alvo'), 'no X target during the drag'));
  const depois = await retangulo('.cartao');
  if (!exigir(depois && Math.abs(antes.y - depois.y - sobe) < 5, 'drag did not move the panel')) return;
  exigir(!(await visivel('.alvo')), 'X target still visible after the drop');
  await arrastar(centro(depois), await centroDoX());
  exigir(!(await visivel('.painel')), 'drop on the X did not remove the panel');
}

try {
  await conectar();
  mkdirSync(saida, { recursive: true });
  await abrir('higher', 'en');
  const telas = await avaliar(() => Object.entries(TELAS).map(([id, t]) => ({ id, idiomas: t.idiomas, prefixo: t.prefixo || 'tela' })));

  const fontes = async seletor => {
    const { root } = await cdp('DOM.getDocument');
    const { nodeId } = await cdp('DOM.querySelector', { nodeId: root.nodeId, selector: seletor });
    return (await cdp('CSS.getPlatformFontsForNode', { nodeId })).fonts.map(f => `${f.familyName}${f.isCustomFont ? ' (web)' : ''}`);
  };
  for (const idioma of ['en', 'ru']) {
    await abrir('higher', idioma);
    for (const [seletor, familia] of [['.palavra', 'Anybody'], ['.frase p', 'Atkinson']]) {
      const usadas = await fontes(seletor);
      console.log(`font ${idioma} ${seletor}: ${usadas.join(', ')}`);
      if (idioma === 'en' && !usadas.some(u => u.includes(familia) && u.endsWith('(web)'))) falhar('fonts', `${familia} did not load over file://`);
    }
  }

  let gravadas = 0;
  for (const { id, idiomas, prefixo } of telas) for (const idioma of idiomas) for (const dp of [360, 412]) {
    const onde = `${id} ${idioma} ${dp}dp`;
    await tamanho(LARGURAS[dp]);
    await abrir(id, idioma);
    if (quebrar === 'termos') await avaliar(() => document.getElementById('fone').append('Open the window on your PC'));
    for (const p of new Set([...await avaliar(medirTextos), ...await avaliar(medirTelas)])) falhar(onde, p);

    for (const r of await avaliar(() => [...document.querySelectorAll('.ponto')].map(p => p.getBoundingClientRect().toJSON()))) {
      if (Math.min(r.width, r.height) < 48 * DP - 0.5) falhar(onde, `touch target ${(r.width / DP).toFixed(1)}x${(r.height / DP).toFixed(1)} dp < 48`);
    }
    const c = id !== 'dragging' && await retangulo('.zona .cartao');
    if (c) {                                                            // the round, and its free strip, scale with the width
      const { topo, base, folga, maximo } = await avaliar(() => ZONA);
      const j = LARGURAS[dp] / 1080, margem = (dp === 412 ? folga : 1) * DP;
      console.log(`card ${id} ${idioma} ${dp}dp: ${(c.top / DP).toFixed(1)}-${(c.bottom / DP).toFixed(1)} dp, height ${(c.height / DP).toFixed(1)} dp`);
      if (c.top < topo * j + margem - 0.5 || c.bottom > base * j - margem + 0.5 || c.height > maximo * DP + 0.5) falhar(onde, 'card leaves the free strip');
    }
    if (dp !== 412) continue;

    const png = Buffer.from((await cdp('Page.captureScreenshot', { format: 'png',
      ...(quebrar === 'png' && { clip: { x: 0, y: 0, width: 1080, height: 2399, scale: 1 } }) })).data, 'base64');
    const [w, h] = [png.readUInt32BE(16), png.readUInt32BE(20)];
    if (w !== 1080 || h !== 2400) falhar(onde, `PNG is ${w}x${h}, not 1080x2400`);
    else if (!quebrar) { writeFileSync(join(saida, `${prefixo}-${id}-${idioma}.png`), png); gravadas++; }
  }
  await navegacao();
  await gestos(false);
  await gestos(true);
  console.log(`${gravadas} PNGs written`);
} catch (e) {
  falhar('script', e.stack);
} finally {
  clearTimeout(prazo);
  if (ws?.readyState === WebSocket.OPEN) { sessao = undefined; await cdp('Browser.close').catch(() => {}); ws.close(); }
  await Promise.race([new Promise(r => chrome.exitCode === null ? chrome.once('exit', r) : r()), esperar(5000)]);
  chrome.kill();                                                        // only the Chrome this script opened
  try { rmSync(perfil, { recursive: true, force: true, maxRetries: 10, retryDelay: 200 }); } catch {}
}

if (falhas.length) console.error(`FAIL (${falhas.length})\n` + [...new Set(falhas)].slice(0, 40).join('\n'));
else console.log('OK');
process.exitCode = falhas.length ? 1 : 0;
