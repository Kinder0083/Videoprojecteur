// Tests de comportement du script injecté (build/kiosk.js), exécuté dans un faux navigateur minimal.
// Usage : node launcher/test/kiosk-behavior.js build/kiosk.js   → « kiosk.js : N comportements OK » ou échecs (code 1).
'use strict';
const fs = require('fs');
const vm = require('vm');

const SRC = fs.readFileSync(process.argv[2], 'utf8');
const TOKEN = 'jeton-test'; // jeton passé par KioskScriptDump
let passes = 0, fails = 0;
function ok(name, cond) { if (cond) passes++; else { fails++; console.log('FAIL ' + name); } }

// --- horloge simulée (Date.now, setTimeout, setInterval) ---
function makeClock() {
  let now = 1e9, id = 0, intervals = 0;
  const t = new Map();
  return {
    now: () => now,
    intervals: () => intervals,
    setTimeout(f, ms) { t.set(++id, { f, at: now + (ms || 0) }); return id; },
    setInterval(f, ms) { intervals++; t.set(++id, { f, at: now + ms, every: ms }); return id; },
    clear(i) { t.delete(i); },
    advance(ms) {
      const end = now + ms;
      for (;;) {
        let nx = null, nid = null;
        for (const [k, v] of t) if (v.at <= end && (nx === null || v.at < nx.at)) { nx = v; nid = k; }
        if (!nx) break;
        now = nx.at;
        if (nx.every) nx.at += nx.every; else t.delete(nid);
        nx.f();
      }
      now = end;
    },
  };
}

// --- faux DOM : éléments, shadow roots, animations ---
class Style { constructor() { this.props = {}; } setProperty(k, v) { this.props[k] = v; } }
class Node_ {
  constructor() { this.children = []; }
  appendChild(c) { this.children.push(c); c.parent = this; c.isConnected = true; return c; }
  descendants() { const out = []; const walk = (n) => { for (const c of n.children) { out.push(c); walk(c); } }; walk(this); return out; }
  querySelectorAll(sel) { const d = this.descendants(); return sel === '*' ? d : d.filter((e) => e.tag === sel); }
  querySelector(sel) { return this.querySelectorAll(sel)[0] || null; }
  getElementById(id) { return this.descendants().find((e) => e.id === id) || null; }
}
class El extends Node_ {
  constructor(tag) { super(); this.tag = tag; this.shadowRoot = null; this.isConnected = false; this.style = new Style(); this.id = ''; }
  shadow() { this.shadowRoot = new Root(); return this.shadowRoot; }
  remove() { const p = this.parent; p.children.splice(p.children.indexOf(this), 1); this.isConnected = false; }
}
class Root extends Node_ { constructor() { super(); this.anims = []; } getAnimations() { return this.anims; } }
function anim(iterations, duration) {
  return {
    effect: { getTiming: () => ({ iterations, duration, delay: 0 }) },
    playState: 'running', currentTime: 0,
    pause() { this.playState = 'paused'; },
  };
}

/** Une page HA complète : home-assistant (hass), hui-root (en-tête), carte énergie animée. */
function page(opts) {
  opts = opts || {};
  const clk = makeClock();
  const doc = new Root();
  doc.documentElement = new El('html');
  doc.head = new El('head');
  doc.createElement = (tag) => new El(tag);
  doc.scrollingElement = { scrollHeight: opts.scroll || 1000, clientHeight: 1000 };
  const ha = doc.appendChild(new El('home-assistant'));
  ha.hass = opts.noHass ? null : {
    connected: true,
    states: { 'weather.ideaux4': { state: 'sunny' }, 'sensor.ideaux4_temperature': { state: '21.5' } },
    services: [],
    callService(d, s, data) { this.services.push([d, s, data]); return Promise.resolve(); },
  };
  let card = null, loop = null, once = null;
  if (!opts.login) {
    const haRoot = ha.shadow();
    const hui = haRoot.appendChild(new El('hui-root'));
    const view = hui.shadow().appendChild(new El('div'));
    view.id = 'view'; view.scrollHeight = opts.scroll || 1000; view.clientHeight = 1000;
    const mkCard = () => {
      const c = haRoot.appendChild(new El('energy-flow-card'));
      const a = anim(Infinity, 2000);
      c.shadow().anims.push(a);
      return { c, a };
    };
    ({ c: card, a: loop } = mkCard());
    once = anim(1, 300);
    card.shadowRoot.anims.push(once);
    page.recreate = () => { card.remove(); const n = mkCard(); card = n.c; return n.a; };
  }
  const store = (init) => { const m = Object.assign({}, init); return { getItem: (k) => (k in m ? m[k] : null), setItem: (k, v) => { m[k] = String(v); }, m }; };
  const ls = store(opts.storage === false ? {} : { dockedSidebar: '"always_hidden"', selectedTheme: '{"theme":"default","dark":true}' });
  const ss = store({});
  const calls = [];
  const bridge = {
    log: (...a) => calls.push(['log'].concat(a)),
    onStatus: (...a) => calls.push(['onStatus'].concat(a)),
    onPress: (...a) => calls.push(['onPress'].concat(a)),
  };
  const listeners = {};
  const ctx = {
    HyBridge: bridge, document: doc, localStorage: ls, sessionStorage: ss, JSON, Math, String, Promise,
    Date: { now: clk.now }, setTimeout: clk.setTimeout, setInterval: clk.setInterval,
    clearTimeout: clk.clear, clearInterval: clk.clear,
    location: { reloads: 0, reload() { this.reloads++; } },
    history: { pushed: [], pushState(s, t, p) { this.pushed.push(p); } },
    CustomEvent: function (type, init) { this.type = type; this.detail = init && init.detail; },
    addEventListener: (type, f) => { (listeners[type] = listeners[type] || []).push(f); },
    dispatchEvent: (ev) => { (listeners[ev.type] || []).forEach((f) => f(ev)); },
  };
  ctx.window = ctx;
  vm.createContext(ctx);
  const run = () => vm.runInContext(SRC, ctx);
  run();
  const logs = () => calls.filter((c) => c[0] === 'log').map((c) => c[2]);
  return { clk, ctx, ha, calls, logs, run, ls, ss, loop: () => loop, once: () => once, card: () => card };
}

const flush = () => new Promise((r) => setImmediate(r));

(async function main() {
  // garde : injecté deux fois (rechargement de l'onglet), le script ne s'installe qu'une fois
  { const p = page(); const n = p.clk.intervals(); p.run(); ok('une seule installation', p.clk.intervals() === n); }

  // réglages HA (barre latérale masquée, thème sombre) : écrits puis un seul rechargement
  { const p = page({ storage: false });
    ok('barre latérale masquée mémorisée', p.ls.m.dockedSidebar === '"always_hidden"');
    ok('thème sombre mémorisé', JSON.parse(p.ls.m.selectedTheme).dark === true);
    ok('un rechargement pour les appliquer', p.ctx.location.reloads === 1 && p.ss.m.hyReload === '1'); }
  { const p = page(); ok('réglages déjà là : pas de rechargement', p.ctx.location.reloads === 0); }

  // en-tête de vue masqué sur un tableau de bord, page de connexion laissée intacte
  { const p = page(); p.clk.advance(600);
    const hui = p.ha.shadowRoot.querySelector('hui-root');
    ok('en-tête masqué', !!hui.shadowRoot.getElementById('hy-kiosk') && hui.style.props['--header-height'] === '0px');
    ok('kiosk:ok journalisé', p.logs().includes('kiosk:ok')); }
  { const p = page({ login: true }); p.clk.advance(25000);
    ok('page de connexion : rien de masqué', !p.logs().includes('kiosk:ok')); }

  // tout tient à l'écran : zoom réduit jusqu'à ce que la vue ne déborde plus, jamais sous ZMIN
  { const p = page({ scroll: 1000 }); p.clk.advance(8000); ok('vue qui tient : zoom maximal', p.ctx.document.documentElement.style.zoom === '1.25'); }
  { const p = page({ scroll: 2000 }); p.clk.advance(8000); ok('vue qui déborde : zoom réduit et borné', p.ctx.document.documentElement.style.zoom === '0.6'); }

  // état envoyé à l'app : « connecté|condition|température »
  { const p = page(); p.clk.advance(3100);
    const st = p.calls.find((c) => c[0] === 'onStatus');
    ok('état envoyé', !!st && st[st.length - 1] === '1|sunny|21.5'); }

  // appui sur un bouton HA demandé par l'app
  { const p = page(); p.ctx.__hy.press('input_button.x'); await flush();
    ok('service appelé', JSON.stringify(p.ha.hass.services[0]) === JSON.stringify(['input_button', 'press', { entity_id: 'input_button.x' }]));
    const pr = p.calls.find((c) => c[0] === 'onPress');
    ok('résultat renvoyé', !!pr && pr[pr.length - 2] === 'input_button.x' && pr[pr.length - 1] === true); }
  { const p = page({ noHass: true }); p.ctx.__hy.press('input_button.x'); await flush();
    const pr = p.calls.find((c) => c[0] === 'onPress');
    ok('HA absent : échec renvoyé', !!pr && pr[pr.length - 1] === false); }

  // navigation d'onglet sans recharger la page
  { const p = page(); p.ctx.__hy.nav('/ma-maison/volets'); ok('navigation interne', p.ctx.history.pushed[0] === '/ma-maison/volets'); }

  // carte énergie : rafale de 10 s par pas, puis figée à mi-parcours ; les animations finies ne sont pas touchées
  { const p = page(); p.clk.advance(2000);
    const a = p.loop();
    ok('rafale : boucle mise en pause et avancée par pas', a.playState === 'paused' && a.currentTime > 0 && a.currentTime !== 1000);
    ok('animation finie non touchée', p.once().playState === 'running');
    p.clk.advance(10000);
    ok('après la rafale : figée à mi-parcours', a.playState === 'paused' && a.currentTime === 1000);
    p.ctx.__hy.burst(10000); p.clk.advance(1000);
    ok('rafale relancée par l\'app', a.currentTime !== 1000);
    p.clk.advance(12000);
    // HA recrée la carte (reconnexion, mise à jour du tableau de bord) : la nouvelle carte doit être figée aussi
    const b = page.recreate(); p.clk.advance(2000);
    ok('carte recréée : nouvelle boucle figée', b.playState === 'paused' && b.currentTime === 1000); }

  // jeton : chaque appel au pont porte le jeton de la page principale (les iframes ne le connaissent pas)
  { const p = page(); p.clk.advance(4000); p.ctx.__hy.press('input_button.x'); await flush();
    ok('appels au pont présents', p.calls.length > 3);
    ok('jeton sur chaque appel au pont', p.calls.every((c) => c[1] === TOKEN)); }

  console.log(fails === 0 ? 'kiosk.js : ' + passes + ' comportements OK' : 'ECHEC kiosk.js : ' + fails + ' échecs, ' + passes + ' réussis');
  process.exit(fails === 0 ? 0 : 1);
})();
