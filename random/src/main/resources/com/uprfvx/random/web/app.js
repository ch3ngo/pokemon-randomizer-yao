/* Pokemon Randomizer YAO, local web interface. Part of a fork of UPR-FVX (GPL-3.0-or-later). */
'use strict';

// ------------------------------------------------------------------ helpers
// append and replaceChildren turn null into the text "null"; the interface passes null for "nothing here", so skip those
(function () {
  const keep = (kids) => kids.flat().filter((k) => k !== null && k !== undefined && k !== false);
  for (const proto of [Element.prototype, DocumentFragment.prototype]) {
    const append = proto.append; const replace = proto.replaceChildren;
    proto.append = function (...kids) { return append.apply(this, keep(kids)); };
    proto.replaceChildren = function (...kids) { return replace.apply(this, keep(kids)); };
  }
})();

const $ = (sel, root = document) => root.querySelector(sel);
const $$ = (sel, root = document) => Array.from(root.querySelectorAll(sel));

function h(tag, props, ...kids) {
  const el = document.createElement(tag);
  for (const [k, v] of Object.entries(props || {})) {
    if (v === false || v === null || v === undefined) continue;
    if (k === 'class') el.className = v;
    else if (k === 'html') el.innerHTML = v;
    else if (k === 'text') el.textContent = v;
    else if (k.startsWith('on') && typeof v === 'function') el.addEventListener(k.slice(2).toLowerCase(), v);
    else if (k === 'style' && typeof v === 'object') Object.assign(el.style, v);
    else el.setAttribute(k, v === true ? '' : v);
  }
  for (const kid of kids.flat()) {
    if (kid === null || kid === undefined || kid === false) continue;
    el.append(kid.nodeType ? kid : document.createTextNode(String(kid)));
  }
  return el;
}

const ICON = {
  dice: '<svg width="30" height="30" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round"><rect x="13" y="2" width="9" height="9" rx="2"/><rect x="2" y="12" width="10" height="10" rx="2"/><g fill="currentColor" stroke="none"><circle cx="15.4" cy="4.4" r="1"/><circle cx="17.5" cy="6.5" r="1"/><circle cx="19.6" cy="8.6" r="1"/><circle cx="4.6" cy="14.6" r="1"/><circle cx="9.4" cy="14.6" r="1"/><circle cx="7" cy="17" r="1"/><circle cx="4.6" cy="19.4" r="1"/><circle cx="9.4" cy="19.4" r="1"/></g></svg>',
  search: '<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><circle cx="11" cy="11" r="7"/><path d="M20 20l-3.5-3.5"/></svg>',
  folder: '<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linejoin="round"><path d="M3 6a2 2 0 012-2h4l2 2h8a2 2 0 012 2v9a2 2 0 01-2 2H5a2 2 0 01-2-2z"/></svg>',
  rom: '<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linejoin="round"><rect x="4" y="3" width="16" height="18" rx="2"/><path d="M8 7h8M8 11h8M8 15h4"/></svg>',
  plus: '<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round"><path d="M12 5v14M5 12h14"/></svg>',
  x: '<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round"><path d="M6 6l12 12M18 6L6 18"/></svg>',
  play: '<svg width="18" height="18" viewBox="0 0 24 24" fill="currentColor"><path d="M7 4l13 8-13 8z"/></svg>',
  up: '<svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="M12 19V5M5 12l7-7 7 7"/></svg>',
};
const icon = (name) => h('span', { html: ICON[name], style: { display: 'inline-flex' } });

const esc = (s) => String(s).replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
const fmtPct = (n) => (Math.round(n * 10) / 10).toString();
const clamp = (v, lo, hi) => Math.max(lo, Math.min(hi, v));
const sameJson = (a, b) => JSON.stringify(a) === JSON.stringify(b);

function safeStorage(op, key, value) {
  try {
    if (op === 'get') return window.localStorage.getItem(key);
    if (op === 'set') window.localStorage.setItem(key, value);
    if (op === 'del') window.localStorage.removeItem(key);
  } catch (e) { /* storage can be blocked, the page works without it */ }
  return null;
}

function toast(message, kind = 'info', ms = 4800) {
  const t = h('div', { class: 'toast ' + kind, text: message });
  $('#toasts').append(t);
  setTimeout(() => t.remove(), ms);
}

// ------------------------------------------------------------------ api
const TOKEN = (() => {
  const fromUrl = new URLSearchParams(location.search).get('t');
  if (fromUrl) {
    try { sessionStorage.setItem('yao.token', fromUrl); } catch (e) { /* ignore */ }
    history.replaceState(null, '', location.pathname);
    return fromUrl;
  }
  try { return sessionStorage.getItem('yao.token') || ''; } catch (e) { return ''; }
})();

async function api(path, body) {
  const opts = { headers: { 'X-YAO-Token': TOKEN } };
  if (body !== undefined) {
    opts.method = 'POST';
    opts.headers['Content-Type'] = 'application/json';
    opts.body = JSON.stringify(body);
  }
  let res;
  try { res = await fetch(path, opts); } catch (e) { throw new Error('The program is not answering. Is its window still open?'); }
  let data = {};
  try { data = await res.json(); } catch (e) { /* not json */ }
  if (res.status === 401) throw new Error('This page was opened without the launcher. Start the program again and use the address it prints.');
  if (data && data.ok === false && data.error) {
    const err = new Error(data.error);
    err.data = data;
    throw err;
  }
  return data;
}

// Added (11/10/2026): streams a dropped file's bytes to the server, which saves it to a real path on this
// machine and hands that path back. A browser never exposes a dropped file's actual filesystem path (only its
// name and content), but the randomizer works with paths, so this is how drag-and-drop gets it one. `body: file`
// lets fetch() stream the File object straight to the network without first reading it into a JS byte array or
// string, which matters here since ROMs (especially decrypted 3DS dumps) can be several gigabytes.
async function uploadFile(file) {
  let res;
  try {
    res = await fetch('/api/upload', {
      method: 'POST',
      headers: { 'X-YAO-Token': TOKEN, 'X-File-Name': encodeURIComponent(file.name), 'Content-Type': 'application/octet-stream' },
      body: file,
    });
  } catch (e) { throw new Error('The program is not answering. Is its window still open?'); }
  let data = {};
  try { data = await res.json(); } catch (e) { /* not json */ }
  if (res.status === 401) throw new Error('This page was opened without the launcher. Start the program again and use the address it prints.');
  if (data && data.ok === false && data.error) throw new Error(data.error);
  return data;
}

// Added (11/10/2026): opens the OS's own file dialog on the server (this is a local-only program, so the server
// and the browser are the same machine), replacing the old in-browser custom file picker the user reported
// showed broken paths. `mode` is 'open' or 'save'; `filter` is 'rom', 'png' or '' for none. Falls back to telling
// the caller to use the plain manual path text field (always present next to every "Browse" button) when no
// display is available, for example a genuinely headless/remote run of this program.
async function nativeBrowse({ mode, filter, title, startDir, onPick }) {
  let data;
  try {
    data = await api('/api/native-dialog', { mode: mode || 'open', filter: filter || '', title: title || '', startDir: startDir || '' });
  } catch (e) { toast(e.message, 'bad'); return; }
  if (!data.ok) { toast((data.error || 'The native file dialog could not be opened.') + ' Type the path in the field instead.', 'bad', 8000); return; }
  if (data.path) onPick(data.path);
}

// Added (13/10/2026, web UI feedback): a plain `input.value = path` leaves the text field scrolled to its start,
// so a long path only ever shows its beginning ("C:\Users\..."), the part that is the same for every file, instead
// of the end that actually tells folders and files apart. Called right after setting the value of any path field.
function showPathEnd(input) {
  input.scrollLeft = input.scrollWidth;
  try { input.setSelectionRange(input.value.length, input.value.length); } catch (e) { /* not a text-like input */ }
}

// ------------------------------------------------------------------ state
const S = {
  info: null, rom: null, schema: null, defaults: {}, values: {}, yao: null,
  items: [], species: [], moves: [], evoTypes: [],
  view: 'game', section: 'general', search: '', openGroups: new Set(),
  job: null, run: { output: '', seed: '', guide: false, log: true, consent: false, previewStarters: true },
};

function defaultYao() {
  return {
    shinyPercent: 0, locke: 'none', keepBasicShopItems: false, protectedItems: [], shopItems: [],
    boostFloor: 0, boostPercent: 0, statEdits: [], megaFinale: { gymLeaders: false, league: false, evilBosses: false, otherBosses: false, everyone: false, replace: false, fromLevel: 0, normalPoint: false }, battleStyleRules: [], playerSprites: { male: '', female: '' }, evolutions: [], removals: [], evolutionScale: { enabled: false, minLevel: 30, percent: 20, scope: 'all', minGap: 10, singleFloor: 30 }, fullyEvolvedByLevel: 0, stoneEvolutionsAlsoLevel: false,
    incrementalMovesets: true, movesetCurveMode: 'balanced', movesetCurveBoss: true, movesetCurveImportant: true, movesetCurveRegular: true, movesetEarlyCeiling: 64, movesetLateCeiling: 155, movesetEarlyFloor: 25, movesetLateFloor: 65, movesetCustomCurve: [
      { level: 14, floor: 28, ceiling: 66 },
      { level: 26, floor: 42, ceiling: 88 },
      { level: 42, floor: 58, ceiling: 124 },
      { level: 60, floor: 65, ceiling: 155 },
    ], movesetsMatchStats: true, movesetsMatchStatsStartLevel: 0, movesetsDropWeakLate: true, movesetsDropWeakStartLevel: 0, movesetsAllowStatus: true, trainerItems: 'tiered', regularTrainersKeepItems: false,
    typeEdits: [], moveEdits: [], healingMovePp: 0, boostingMovePp: 0, protectingMovePp: 0, tradeAnyPokemon: false, staticNoLegendaries: false, staticNoUltraBeasts: false, tradeNoLegendaries: false, tradeNoUltraBeasts: false, gauntletMode: 'cap', gauntletCap: 3, earlyGameTeamCap: true, earlyGameTeamCapMode: 'safe', earlyGameProtectRival1: true, earlyGameTrimOversized: true, earlyGameCustomSteps: [
      { maxBaseLevel: 6, maxPokemon: 2 },
      { maxBaseLevel: 14, maxPokemon: 3 },
      { maxBaseLevel: 20, maxPokemon: 4 },
    ], stoneEvolutionLearnsets: false, earlyPlayerMega: false, earlyPlayerMegaMilestone: 'start', disableEnemyMegas: false, npcGiftItemsMode: 'tms_only', allowBerriesInBadItems: false, lockeReviveReplacements: [25], noPrematureEvosWild: true, noPrematureEvosRegularTrainers: true, noPrematureEvosBossTrainers: true, noPrematureEvosStatic: false, incrementalDifficulty: 'off', incrementalDifficultyWild: true, incrementalDifficultyRegularTrainers: true, incrementalDifficultyBossTrainers: true, incrementalDifficultyStatic: false, incrementalDifficultyBands: [
      { maxLevel: 12, minBst: 0, maxBst: 420, legendaries: 'none' },
      { maxLevel: 22, minBst: 0, maxBst: 490, legendaries: 'none' },
      { maxLevel: 32, minBst: 0, maxBst: 555, legendaries: 'none' },
      { maxLevel: 42, minBst: 0, maxBst: 610, legendaries: 'no_strong' },
      { maxLevel: 100, minBst: 0, maxBst: 9999, legendaries: 'all' },
    ], hardLevelCaps: false, spoilerFreeAbilityCapsule: false, shopItemCount: 0, tmShopItemCount: 0,
    levelModifier: 0, levelModifierMode: 'percent', levelTargetLeague: 85, levelCurveShape: 'gentle',
    levelFlatDelta: 0, levelCustomCaps: [], levelScaleWildAndStatic: true, removeNativeLevelCaps: false, trainerMaxLevelSpread: -1, trainerSpreadScope: 'all', tmScope: 'follow',
    excludedAbilities: [], excludedMovesAll: [], excludedMovesTms: [], excludedMovesTutors: [], excludedMovesLearnsets: [],
    independentSectionSeeds: true, starterReroll: 0,
    eggBox: { count: 0, legendary: 'any', stages: [], basicOnly: false, duplicates: false },
  };
}

function persist() {
  safeStorage('set', 'yao.state.v1', JSON.stringify({ values: S.values, yao: S.yao, run: { seed: S.run.seed, guide: S.run.guide, log: S.run.log, previewStarters: S.run.previewStarters } }));
}

function restore() {
  const raw = safeStorage('get', 'yao.state.v1');
  if (!raw) return;
  try {
    const saved = JSON.parse(raw);
    for (const [k, v] of Object.entries(saved.values || {})) if (k in S.defaults) S.values[k] = v;
    if (saved.yao) { S.yao = Object.assign(defaultYao(), saved.yao); if (!Array.isArray(S.yao.moveEdits)) S.yao.moveEdits = []; S.yao.megaFinale = Object.assign(defaultYao().megaFinale, S.yao.megaFinale || {}); if (!Array.isArray(S.yao.battleStyleRules)) S.yao.battleStyleRules = []; }
    if (saved.run) Object.assign(S.run, saved.run);
  } catch (e) { /* damaged saved state is ignored */ }
}

function isHiddenField(key) { return !!(S.schema && (S.schema.hiddenFields || []).includes(key)); }
function isHiddenGroup(id) { return !!(S.schema && (S.schema.hiddenGroups || []).includes(id)); }

function allFields() {
  const out = [];
  if (!S.schema) return out;
  for (const sec of S.schema.sections) for (const g of sec.groups) { if (g.main) out.push(g.main); out.push(...g.fields); }
  return out;
}

function changedCount(section) {
  let n = 0;
  for (const sec of S.schema.sections) {
    if (section && sec.id !== section) continue;
    for (const g of sec.groups) for (const f of [g.main, ...g.fields]) {
      if (f && f.key in S.defaults && !isHiddenGroup(g.id) && !isHiddenField(f.key) && !sameJson(S.values[f.key], S.defaults[f.key])) n++;
    }
  }
  return n;
}

// Added (15/10/2026, v1.1.0): the server keeps stat edits and type edits apart, this interface edits them in ONE
// row per Pokemon (the "Pokemon modifier"). A row with mode 'none' only changes types. These two functions convert
// between the two shapes: fromServerYao() when settings come from the server, cleanYao() before they are sent.
function fromServerYao(r) {
  const y = Object.assign(defaultYao(), r || {});
  y.statEdits = (y.statEdits || []).map((e) => Object.assign({ primary: '', secondary: '' }, e));
  for (const te of (y.typeEdits || [])) {
    let row = y.statEdits.find((e) => e.species === te.species);
    if (!row) { row = { species: te.species, mode: 'none', percent: 10, hp: 0, attack: 0, defense: 0, spatk: 0, spdef: 0, speed: 0, primary: '', secondary: '' }; y.statEdits.push(row); }
    row.primary = te.primary || ''; row.secondary = te.secondary || '';
  }
  y.typeEdits = [];
  if (!Array.isArray(y.moveEdits)) y.moveEdits = [];
  return y;
}

// rows that are still half filled in are not sent and do not count
function cleanYao() {
  const y = JSON.parse(JSON.stringify(S.yao));
  y.typeEdits = y.statEdits.filter((e) => e.species > 0 && (e.primary || e.secondary)).map((e) => ({ species: e.species, primary: e.primary || '', secondary: e.secondary || '' }));
  y.statEdits = y.statEdits.filter((e) => e.mode !== 'none').map((e) => { const c = Object.assign({}, e); delete c.primary; delete c.secondary; return c; });
  y.moveEdits = y.moveEdits.filter((e) => e.move > 0 && Object.keys(e.values || {}).length);
  y.shopItems = y.shopItems.filter((i) => i.id > 0);
  y.protectedItems = y.protectedItems.filter((i) => i > 0);
  y.statEdits = y.statEdits.filter((e) => e.species > 0);
  y.removals = y.removals.filter((r) => r.from > 0 && r.to > 0);
  y.evolutions = y.evolutions.filter((e) => e.from > 0 && e.to > 0);
  // Added (11/10/2026, web UI feedback item 28): the evolution level scale now has its own explicit toggle
  // instead of implicitly being "off" only at 0%, so a disabled toggle must zero the percentage sent to the
  // server too, the same way a disabled checkbox's sub-options are left out everywhere else in this interface.
  if (!y.evolutionScale.enabled) y.evolutionScale.percent = 0;
  return y;
}

function megaAny(m) { return !!(m.gymLeaders || m.league || m.evilBosses || m.otherBosses || m.everyone); }

function yaoCount() {
  const y = cleanYao(); let n = 0;
  if (y.shinyPercent > 0) n++;
  if (y.locke !== 'none') n++;
  if (y.shopItems.length) n++;
  if (y.keepBasicShopItems || y.protectedItems.length) n++;
  if (y.boostFloor > 0 || y.boostPercent > 0 || y.statEdits.length || y.typeEdits.length) n++;
  if (y.moveEdits.length) n++;
  if (y.healingMovePp > 0) n++;
  if (y.tradeAnyPokemon) n++;
  if (y.staticNoLegendaries) n++;
  if (y.staticNoUltraBeasts) n++;
  if (y.tradeNoLegendaries) n++;
  if (y.tradeNoUltraBeasts) n++;
  if (y.gauntletMode && y.gauntletMode !== 'cap') n++;
  else if (y.gauntletCap && y.gauntletCap !== 3) n++;
  if (y.stoneEvolutionLearnsets) n++;
  if (y.earlyPlayerMega) n++;
  if (y.hardLevelCaps) n++;
  if (y.spoilerFreeAbilityCapsule) n++;
  if (y.boostingMovePp > 0) n++;
  if (y.protectingMovePp > 0) n++;
  if (y.shopItemCount > 0 || y.tmScope !== 'follow' || globalLevelsOn() || y.removeNativeLevelCaps || (y.trainerMaxLevelSpread != null && y.trainerMaxLevelSpread >= 0)) n++;
  if (y.evolutions.length || y.removals.length || y.evolutionScale.percent > 0 || y.fullyEvolvedByLevel > 0 || y.stoneEvolutionsAlsoLevel) n++;
  if (y.excludedAbilities && y.excludedAbilities.length) n++;
  if ((y.excludedMovesAll && y.excludedMovesAll.length) || (y.excludedMovesTms && y.excludedMovesTms.length) || (y.excludedMovesTutors && y.excludedMovesTutors.length) || (y.excludedMovesLearnsets && y.excludedMovesLearnsets.length)) n++;
  if (y.eggBox.count > 0) n++;
  if (y.incrementalMovesets === false || y.movesetsMatchStats === false || y.movesetsDropWeakLate === false || y.movesetsAllowStatus === false || y.trainerItems === 'unchanged' || y.regularTrainersKeepItems) n++;
  if (y.incrementalDifficulty && y.incrementalDifficulty !== 'off') n++;
  if ((megaAny(y.megaFinale) || y.disableEnemyMegas) && S.rom.features.megas) n++;
  if (y.battleStyleRules.length && S.rom.features.battleStyles && S.rom.features.battleStyles.length) n++;
  if ((y.playerSprites.male || y.playerSprites.female) && S.rom.features.playerSprites.available) n++;
  return n;
}

// ------------------------------------------------------------------ tooltips
const tip = { el: null, timer: null };
function showTip(target, text) {
  if (!text) return;
  const el = tip.el || (tip.el = $('#tip'));
  el.textContent = text;
  el.classList.add('show');
  const r = target.getBoundingClientRect();
  const w = el.offsetWidth, hgt = el.offsetHeight;
  let x = r.left + r.width / 2 - w / 2;
  let y = r.bottom + 10;
  if (y + hgt > innerHeight - 8) y = r.top - hgt - 10;
  el.style.left = clamp(x, 8, innerWidth - w - 8) + 'px';
  el.style.top = clamp(y, 8, innerHeight - hgt - 8) + 'px';
}
function hideTip() { (tip.el || $('#tip')).classList.remove('show'); }
// Updated (03/12/2026): points every "i" wiki link to our own bilingual YAO Wiki at pokerandom-yao.chengo.dev
// (automatically opening /es/ when the interface is in Spanish).
const WIKI_BASE = 'https://pokerandom-yao.chengo.dev/';
const WIKI = (() => {
  const m = {};
  const set = (keys, page) => keys.forEach((k) => { m[k] = page + '#' + k; });
  set(['changeImpossibleEvolutions', 'makeEvolutionsEasier', 'makeEvolutionsEasierLvl', 'removeTimeBasedEvolutions',
       'bstFollowEvolutions', 'baseStatsFollowEvolutions', 'abilitiesFollowEvolutions',
       'estimateLevelForEvolutionImprovements', 'updateBaseStats', 'updateBaseStatsToGeneration',
       'evosSimilarStrength', 'pokemonPalettesMod'], 'options/pokemon.html');
  set(['tmsFollowEvolutions', 'tutorFollowEvolutions', 'updateMoves', 'updateMovesToGeneration',
       'movesetsForceGoodDamaging', 'movesetsGoodDamagingPercent', 'tmsForceGoodDamaging',
       'tmsGoodDamagingPercent', 'tutorsForceGoodDamaging', 'tutorsGoodDamagingPercent',
       'randomizeMoveNames'], 'options/moves.html');
  set(['trainersUsePokemonOfSimilarStrength', 'battleStyle', 'trainersUseLocalPokemon'], 'options/trainers.html');
  set(['similarStrengthEncounters', 'limitMainGameLegendaries', 'useMinimumCatchRate', 'minimumCatchRateLevel'], 'options/wild.html');
  set(['banBadRandomFieldItems', 'banBadRandomShopItems', 'banBadRandomPickupItems'], 'options/items.html');
  set(['typeEffectivenessMod'], 'options/misc.html');
  return m;
})();

function wikiForKey(key) {
  if (!key) return '';
  if (WIKI[key]) return WIKI[key];
  if (S.schema && Array.isArray(S.schema.sections)) {
    for (const sec of S.schema.sections) {
      for (const g of (sec.groups || [])) {
        if ((g.main && g.main.key === key) || (g.fields || []).some((f) => f.key === key)) {
          return 'options/' + sec.id + '.html#' + key;
        }
      }
    }
  }
  return '';
}

function wikiUrl(rel) {
  if (!rel) return '';
  if (/^https?:\/\//.test(rel)) return rel;
  return WIKI_BASE + (I18N.lang === 'es' ? 'es/' : '') + rel;
}

function defaultWikiForTab(cat) {
  const valid = ['general', 'pokemon', 'starters', 'moves', 'trainers', 'difficulty', 'wild', 'items'];
  if (cat && valid.includes(cat)) return 'options/' + cat + '.html';
  if (cat === 'extras') return 'yao-extras.html';
  return 'index.html';
}

function infoButton(text, wiki) {
  if (!text && !wiki) return null;
  // Updated (16/12/2026): every info button links to the bilingual wiki (falling back to the active tab's page).
  const targetWiki = wiki || defaultWikiForTab(S.cat);
  const shown = (text ? text + '\n\n' : '') + 'Click the "i" to open the wiki page that explains this in detail.';
  const b = h('button', { class: 'infobtn wiki', type: 'button', 'aria-label': 'More information (opens the wiki)', text: 'i' });
  b.addEventListener('mouseenter', () => showTip(b, shown));
  b.addEventListener('mouseleave', hideTip);
  b.addEventListener('focus', () => showTip(b, shown));
  b.addEventListener('blur', hideTip);
  b.addEventListener('click', (e) => {
    e.preventDefault();
    window.open(wikiUrl(targetWiki), '_blank', 'noopener');
  });
  return b;
}

// ------------------------------------------------------------------ effects (background, cursor, card spotlight and tilt)
const FX = { on: true, mx: -999, my: -999, rx: -999, ry: -999 };

function initEffects() {
  const reduced = window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches;
  const saved = safeStorage('get', 'yao.fx');
  FX.on = saved === null ? !reduced : saved === '1';
  applyFxFlag();
  $('#fxBtn').addEventListener('click', () => {
    FX.on = !FX.on; safeStorage('set', 'yao.fx', FX.on ? '1' : '0'); applyFxFlag();
    toast(FX.on ? 'Mouse effects on' : 'Mouse effects off');
  });

  const ring = $('.cursor-ring'), dot = $('.cursor-dot');
  window.addEventListener('mousemove', (e) => { FX.mx = e.clientX; FX.my = e.clientY; if (FX.rx < -500) { FX.rx = e.clientX; FX.ry = e.clientY; } });
  window.addEventListener('mousedown', () => ring.classList.add('down'));
  window.addEventListener('mouseup', () => ring.classList.remove('down'));
  document.addEventListener('mouseover', (e) => {
    const hot = e.target.closest && e.target.closest('button, a, input, select, textarea, label.switch, .listrow, .pickbtn');
    ring.classList.toggle('hot', !!hot);
  });

  // spotlight on cards and a gentle tilt on the ones marked as tilt
  document.addEventListener('mousemove', (e) => {
    const card = e.target.closest && e.target.closest('.card, .drop');
    if (!card) return;
    const r = card.getBoundingClientRect();
    card.style.setProperty('--mx', (e.clientX - r.left) + 'px');
    card.style.setProperty('--my', (e.clientY - r.top) + 'px');
    if (FX.on && card.classList.contains('tilt')) {
      const px = (e.clientX - r.left) / r.width - 0.5, py = (e.clientY - r.top) / r.height - 0.5;
      card.style.transform = `perspective(900px) rotateX(${(-py * 5).toFixed(2)}deg) rotateY(${(px * 6).toFixed(2)}deg) translateZ(0)`;
    }
  });
  document.addEventListener('mouseout', (e) => {
    const card = e.target.closest && e.target.closest('.card.tilt');
    if (card && !card.contains(e.relatedTarget)) card.style.transform = '';
  });

  // ripple on buttons
  document.addEventListener('click', (e) => {
    const b = e.target.closest && e.target.closest('.btn');
    if (!b || !FX.on) return;
    const r = b.getBoundingClientRect();
    const d = Math.max(r.width, r.height);
    const rip = h('span', { class: 'ripple', style: { width: d + 'px', height: d + 'px', left: (e.clientX - r.left - d / 2) + 'px', top: (e.clientY - r.top - d / 2) + 'px' } });
    b.append(rip); setTimeout(() => rip.remove(), 650);
  });

  // background field of points that bend toward the pointer
  const canvas = $('#bg'), ctx = canvas.getContext && canvas.getContext('2d');
  if (!ctx) return;
  let W = 0, H = 0, pts = [], dpr = 1, last = 0;
  const GAP = 44;
  const resize = () => {
    dpr = Math.min(window.devicePixelRatio || 1, 2);
    W = canvas.width = Math.floor(innerWidth * dpr); H = canvas.height = Math.floor(innerHeight * dpr);
    canvas.style.width = innerWidth + 'px'; canvas.style.height = innerHeight + 'px';
    pts = [];
    for (let y = GAP / 2; y < innerHeight + GAP; y += GAP) for (let x = GAP / 2; x < innerWidth + GAP; x += GAP) {
      pts.push({ x, y, ox: x, oy: y, ph: Math.random() * 6.28 });
    }
  };
  resize();
  window.addEventListener('resize', resize);
  const frame = (t) => {
    requestAnimationFrame(frame);
    if (document.hidden) return;
    if (t - last < 30) return; // about 30 frames per second is plenty
    last = t;
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    ctx.clearRect(0, 0, innerWidth, innerHeight);
    FX.rx += (FX.mx - FX.rx) * 0.18; FX.ry += (FX.my - FX.ry) * 0.18;
    const ring = $('.cursor-ring'), dotEl = $('.cursor-dot');
    if (FX.on) {
      ring.style.transform = `translate3d(${FX.rx}px,${FX.ry}px,0)`;
      dotEl.style.transform = `translate3d(${FX.mx}px,${FX.my}px,0)`;
    }
    const light = document.documentElement.dataset.theme === 'light';
    const R = 190;
    for (const p of pts) {
      const dx = FX.on ? FX.rx - p.ox : 9999, dy = FX.on ? FX.ry - p.oy : 9999;
      const d = Math.hypot(dx, dy);
      let k = 0;
      if (d < R) { k = (1 - d / R); p.x = p.ox + dx * k * 0.22; p.y = p.oy + dy * k * 0.22; } else { p.x += (p.ox - p.x) * 0.2; p.y += (p.oy - p.y) * 0.2; }
      const breathe = FX.on ? (Math.sin(t / 1400 + p.ph) + 1) * 0.5 : 0.5;
      const a = light ? 0.12 + breathe * 0.1 + k * 0.6 : 0.10 + breathe * 0.1 + k * 0.75;
      const size = 1.1 + k * 2.6;
      ctx.fillStyle = k > 0.01 ? (k > 0.55 ? `rgba(255,63,168,${a})` : `rgba(38,230,255,${a})`) : (light ? `rgba(70,90,190,${a})` : `rgba(124,146,255,${a})`);
      ctx.beginPath(); ctx.arc(p.x, p.y, size, 0, 6.2832); ctx.fill();
    }
    // a glow under the pointer
    if (FX.on && FX.rx > -500) {
      const g = ctx.createRadialGradient(FX.rx, FX.ry, 0, FX.rx, FX.ry, 260);
      g.addColorStop(0, light ? 'rgba(10,143,181,0.10)' : 'rgba(38,230,255,0.10)'); g.addColorStop(1, 'rgba(0,0,0,0)');
      ctx.fillStyle = g; ctx.fillRect(FX.rx - 260, FX.ry - 260, 520, 520);
    }
  };
  requestAnimationFrame(frame);
}
function applyFxFlag() { document.body.classList.toggle('no-cursor-fx', !FX.on); }

// ------------------------------------------------------------------ modal and pickers
function openModal({ title, body, footer, onClose, wide }) {
  const root = $('#modal-root');
  const close = () => { back.remove(); document.removeEventListener('keydown', onKey); if (onClose) onClose(); };
  const onKey = (e) => { if (e.key === 'Escape') close(); };
  const back = h('div', { class: 'modal-back', onclick: (e) => { if (e.target === back) close(); } });
  const modal = h('div', { class: 'modal', role: 'dialog', 'aria-modal': 'true', 'aria-label': title, style: wide ? { width: 'min(980px,100%)' } : null },
    h('header', null, h('h2', { text: title }), h('button', { class: 'icon-btn', 'aria-label': 'Close', onclick: close }, icon('x'))),
    h('div', { class: 'body' }, body),
    footer ? h('footer', null, footer(close)) : null);
  back.append(modal);
  root.append(back);
  document.addEventListener('keydown', onKey);
  const first = $('input, button.listrow', modal); if (first) first.focus();
  return { close, modal };
}

function openPicker({ title, items, label, sub, onPick, placeholder }) {
  const input = h('input', { type: 'search', placeholder: placeholder || 'Search', 'aria-label': 'Search' });
  const list = h('div', { class: 'stack', style: { gap: '2px', marginTop: '10px' } });
  let handle;
  const draw = () => {
    const q = input.value.trim().toLowerCase();
    list.replaceChildren();
    let shown = 0;
    for (const it of items) {
      const text = label(it);
      if (q && !text.toLowerCase().includes(q) && !String(sub ? sub(it) : '').toLowerCase().includes(q)) continue;
      list.append(h('button', { class: 'listrow', type: 'button', onclick: () => { onPick(it); handle.close(); } }, h('span', { 'data-no-i18n': true, text }), sub ? h('span', { class: 'sub', 'data-no-i18n': true, text: sub(it) }) : null));
      if (++shown >= 250) { list.append(h('div', { class: 'muted', style: { padding: '8px 12px' }, text: 'Keep typing to narrow the list.' })); break; }
    }
    if (!shown) list.append(h('div', { class: 'muted', style: { padding: '8px 12px' }, text: 'Nothing matches.' }));
  };
  input.addEventListener('input', draw);
  handle = openModal({ title, body: h('div', null, input, list) });
  draw();
  input.focus();
}

function speciesName(n) { const s = S.species.find((x) => x.n === n); return s ? s.name : '#' + n; }
function itemName(id) { const s = S.items.find((x) => x.id === id); return s ? s.name : '#' + id; }
function moveName(id) { const s = S.moves.find((x) => x.id === id); return s ? s.name : '#' + id; }

function speciesButton(value, onPick, placeholder, includeForms = false) {
  const b = h('button', { class: 'pickbtn', type: 'button' }, h('span', { class: value ? '' : 'ph', 'data-no-i18n': !!value, text: value ? speciesName(value) : (placeholder || 'Choose a Pokemon') }), h('span', { class: 'faint', text: '▾' }));
  b.addEventListener('click', () => openPicker({ title: 'Choose a Pokemon', items: S.species.filter((s) => includeForms || !s.form), label: (s) => s.name, sub: (s) => '#' + s.n, onPick: (s) => onPick(s.n), placeholder: 'Search by name or number' }));
  return b;
}
// Added (11/10/2026, web UI feedback item 29): `stoneOnly` narrows the picker to this game's own real evolution
// stones (RomSession collects them from the game's own vanilla STONE-family evolutions, see "stone" on each
// item from /api/items), used for the "stone" evolution method so it cannot offer an ordinary consumable.
function itemButton(value, onPick, placeholder, stoneOnly) {
  const pool = stoneOnly ? S.items.filter((i) => i.stone) : S.items;
  const b = h('button', { class: 'pickbtn', type: 'button' }, h('span', { class: value ? '' : 'ph', 'data-no-i18n': !!value, text: value ? itemName(value) : (placeholder || 'Choose an item') }), h('span', { class: 'faint', text: '▾' }));
  b.addEventListener('click', () => openPicker({ title: stoneOnly ? 'Choose an evolution stone' : 'Choose an item', items: pool, label: (s) => s.name, sub: (s) => '#' + s.id, onPick: (s) => onPick(s.id), placeholder: 'Search by name or number' }));
  return b;
}
function moveButton(value, onPick) {
  const b = h('button', { class: 'pickbtn', type: 'button' }, h('span', { class: value ? '' : 'ph', 'data-no-i18n': !!value, text: value ? moveName(value) : 'Choose a move' }), h('span', { class: 'faint', text: '▾' }));
  b.addEventListener('click', () => openPicker({ title: 'Choose a move', items: S.moves, label: (s) => s.name, sub: (s) => '#' + s.id, onPick: (s) => onPick(s.id), placeholder: 'Search by name or number' }));
  return b;
}

// ------------------------------------------------------------------ navigation
function go(view) {
  S.view = view;
  $$('.view').forEach((v) => v.classList.toggle('active', v.id === 'view-' + view));
  $$('#steps button').forEach((b) => b.classList.toggle('active', b.dataset.view === view));
  const render = { game: renderGame, rand: renderRandomizer, run: renderRun }[view];
  if (render) render();
  window.scrollTo({ top: 0, behavior: 'smooth' });
}

function enableSteps() {
  $$('#steps button').forEach((b) => { b.disabled = b.dataset.view !== 'game' && !S.rom; });
}

// ------------------------------------------------------------------ view 1: game
function renderGame() {
  const root = $('#view-game');
  root.replaceChildren();
  const recent = (() => { try { return JSON.parse(safeStorage('get', 'yao.recent') || '[]'); } catch (e) { return []; } })();

  if (!S.rom) {
    const pathInput = h('input', { type: 'text', placeholder: 'Path of your game file, for example C:\\roms\\SoulSilver.nds', 'aria-label': 'Path of the game', value: recent[0] || '' });
    const loadFromInput = () => loadRom(pathInput.value.trim());
    pathInput.addEventListener('keydown', (e) => { if (e.key === 'Enter') loadFromInput(); });
    // Added (11/10/2026): replaces the old in-browser custom file browser (reported broken) with the OS's own
    // file dialog, opened server side, plus dragging a ROM file straight onto this zone. The manual path field
    // above/below always works too, including when no display is available for the native dialog.
    const dropZone = h('div', { class: 'drop', style: { marginTop: '28px' } },
      h('div', { class: 'stack', style: { alignItems: 'center', width: 'min(640px,100%)' } },
        h('div', { class: 'game-name', text: 'Choose your game' }),
        h('div', { class: 'muted', text: 'Game Boy, Game Boy Color, Game Boy Advance, DS and 3DS (decrypted .3ds or .cxi) games' }),
        h('div', { class: 'muted', style: { fontSize: '13px' }, text: 'Drag a game file here, or:' }),
        h('div', { class: 'row wrap', style: { justifyContent: 'center', gap: '10px' } },
          h('button', { class: 'btn primary big', type: 'button', onclick: () => nativeBrowse({ mode: 'open', filter: 'rom', startDir: recent[0] ? recent[0].replace(/[\\/][^\\/]*$/, '') : '', title: 'Choose a game', onPick: (p) => loadRom(p) }) }, icon('folder'), 'Browse for a game'),
          h('button', { class: 'btn big', type: 'button', onclick: () => openPatchDialog(recent[0] ? recent[0].replace(/[\\/][^\\/]*$/, '') : '') }, 'Patch a ROM (.xdelta / .ips / .bps)')),
        h('div', { class: 'row', style: { width: '100%', marginTop: '6px' } }, pathInput, h('button', { class: 'btn', onclick: loadFromInput, text: 'Load' })),
        recent.length ? h('div', { class: 'row wrap', style: { justifyContent: 'center' } }, h('span', { class: 'faint', text: 'Recent:' }), ...recent.slice(0, 4).map((p) => h('button', { class: 'chip', type: 'button', title: p, onclick: () => loadRom(p), text: p.split(/[\\/]/).pop() }))) : null,
      ));
    ['dragenter', 'dragover'].forEach((evt) => dropZone.addEventListener(evt, (e) => { e.preventDefault(); dropZone.classList.add('dragging'); }));
    ['dragleave', 'dragend'].forEach((evt) => dropZone.addEventListener(evt, () => dropZone.classList.remove('dragging')));
    dropZone.addEventListener('drop', async (e) => {
      e.preventDefault();
      dropZone.classList.remove('dragging');
      const file = e.dataTransfer && e.dataTransfer.files && e.dataTransfer.files[0];
      if (!file) return;
      root.replaceChildren(h('div', { class: 'card stack', style: { alignItems: 'center', padding: '60px 20px' } },
        h('div', { class: 'big-number', text: 'Copying ' + file.name + '…' }),
        h('div', { class: 'progress', style: { width: '260px' } }, h('i')),
        h('div', { class: 'muted', text: 'Big 3DS games can take a little while to copy.' })));
      try {
        const up = await uploadFile(file);
        await loadRom(up.path);
      } catch (err) {
        toast(err.message, 'bad', 8000);
        renderGame();
      }
    });
    root.append(
      h('h1', { class: 'hero', html: 'Randomize your <em>Pokemon game</em>.' }),
      h('p', { class: 'lead', text: 'Gen 1 to Gen 7, English and Spanish, with real shiny chances, egg boxes, Locke rules (experimental), your own shop items, stat boosts and editable evolutions. Everything runs on your computer and your original game file is never changed.' }),
      dropZone,
      h('div', { class: 'grid three', style: { marginTop: '22px' } },
        h('div', { class: 'card tilt' }, h('h3', { text: '3DS games' }), h('p', { class: 'muted', text: 'X, Y, Omega Ruby, Alpha Sapphire, Sun, Moon, Ultra Sun and Ultra Moon must be decrypted dumps. They need about 6 GB of memory, which the launcher asks Java for.' })),
        h('div', { class: 'card tilt' }, h('h3', { text: 'English and Spanish' }), h('p', { class: 'muted', text: 'Names of Pokemon, items and moves always come from your game, so everything works in the language of the file you choose.' })),
        h('div', { class: 'card tilt' }, h('h3', { text: 'Nothing leaves your computer' }), h('p', { class: 'muted', text: 'This page talks only to the program on your own machine, including a game dropped onto it. No game data is uploaded anywhere else.' }))),
    );
    return;
  }

  const g = S.rom;
  const f = g.features;
  const health = g.health || {};
  const fmtSize = (bytes) => {
    if (!bytes || bytes <= 0) return '';
    if (bytes >= 1073741824) return (bytes / 1073741824).toFixed(2) + ' GB';
    if (bytes >= 1048576) return (bytes / 1048576).toFixed(1) + ' MB';
    return Math.round(bytes / 1024) + ' KB';
  };
  const feature = (name, a, onText, offText) => h('div', { class: 'feature' }, h('span', { class: 'dot ' + (a.available ? 'on' : 'off') }),
    h('div', null, h('b', { text: name }), h('div', { class: 'muted', style: { fontSize: '13.5px' }, text: a.available ? onText : (a.reason || offText) })));
  const statPill = (label, value) => value ? h('span', { class: 'pill', text: label + ': ' + value }) : null;
  root.append(
    h('h1', { class: 'hero' }, h('span', { 'data-no-i18n': !!g.name, text: g.name || 'Your game' }), ' ', h('em', { text: 'is ready' }), '.'),
    h('div', { class: 'row wrap', style: { margin: '6px 0 22px' } },
      h('span', { class: 'pill cyan', text: 'Generation ' + g.generation }),
      /^[A-Z0-9]{4}$/.test(g.code || '') ? h('span', { class: 'pill', text: g.code }) : null,
      h('span', { class: 'pill', text: g.textLanguage === 'es' ? 'Spanish text' : g.english ? 'English text' : 'Other language' }),
      h('span', { class: 'pill', text: '.' + g.extension }),
      g.integrity.knownHack
        ? h('span', { class: 'pill cyan', text: g.integrity.hackLabel || 'Recognized ROM hack (beta)' })
        : g.integrity.clean ? h('span', { class: 'pill ok', text: 'Clean retail dump' }) : h('span', { class: 'pill bad', text: 'Modified / patched ROM' })),
    g.integrity.knownHack
      ? h('div', { class: 'notice note', style: { marginBottom: '16px' } }, g.integrity.text)
      : !g.integrity.clean ? h('div', { class: 'notice', style: { marginBottom: '16px', whiteSpace: 'pre-wrap' } }, h('b', { text: 'This game file is not an unmodified retail dump. ' }), g.integrity.text) : h('span'),
    h('div', { class: 'grid two' },
      h('div', { class: 'card tilt stack' },
        h('h2', { text: 'Compatibility inspector' }),
        feature('Real shiny chance', f.shiny, 'Any percentage from 0.1 to 100 for wild, static, gift, egg and trainer Pokemon.', 'Not available for this game.'),
        feature('Locke (experimental): Pokemon Centers skip fainted Pokemon', f.lockeCenters, 'Pokemon Centers and whiting out no longer revive fainted Pokemon.', 'Not available for this game. The item part of Locke still works.'),
        feature('Strict in-game EXP level caps', f.hardLevelCaps || { available: false, reason: 'Not implemented for this game yet.' }, 'Blocks battle EXP, Rare Candy and Daycare from passing the next boss level cap.', 'Not implemented for this game yet.'),
        feature('Egg box', f.eggBox, 'The game hands you a box of randomized eggs.', 'Not available for this game yet.'),
        feature('Offer any Pokemon in in-game trades', f.tradeAnyPokemon || { available: false, reason: 'Not available for this game.' }, 'NPC traders accept any offered species while keeping the configured reward.', 'Not available for this game.'),
        feature('Early player Mega access', f.earlyPlayerMega || { available: false, reason: 'Only for Gen 6 and 7 games.' }, 'Mega Evolution works in battle before the story unlock (Mega Stone still required).', 'Only for Gen 6 and 7 games.'),
        feature('Spoiler-free Ability Capsule prompt', { available: !!f.spoilerFreeAbilityCapsule, reason: 'Only for Gen 6 and 7 games.' }, 'Hides the target ability name until you confirm in English and Spanish.', 'Only for Gen 6 and 7 games.'),
        feature('Extra shop items', { available: true, reason: '' }, f.shopsResizable ? 'Your extra items are added to the shops, with the price you choose.' : 'Your extra items are put in the shops with the price you choose. This game\'s shops have a fixed number of slots, so each extra item takes the place of a less important one (extra items never replace everyday supplies).', ''),
        feature('Custom evolutions', { available: f.evolutionEditing, reason: 'Not available for this game.' }, g.generation <= 2 ? 'In this generation only the level of an existing level evolution can change.' : 'Change how a Pokemon evolves, remove evolutions or lower evolution levels.', ''),
      ),
      h('div', { class: 'card tilt stack' },
        h('h2', { text: 'ROM health & file summary' }),
        g.coverUrl ? h('div', { style: { display: 'flex', justifyContent: 'center', padding: '6px 0 10px' } },
          h('img', { src: g.coverUrl, alt: g.name || 'Game box art', style: { maxHeight: '260px', maxWidth: '100%', objectFit: 'contain', borderRadius: '12px', boxShadow: '0 14px 32px rgba(0,0,0,.45)', border: '1px solid rgba(255,255,255,.12)' } })) : null,
        h('div', { class: 'mono', style: { overflowWrap: 'anywhere', color: 'var(--muted)', fontSize: '13px' }, text: g.path }),
        h('div', { class: 'row wrap', style: { gap: '8px' } },
          statPill('Size', fmtSize(health.fileSizeBytes)),
          statPill('Species', health.speciesCount),
          statPill('Moves', health.movesCount),
          statPill('Trainers', health.trainersCount),
          statPill('Statics & gifts', health.staticsCount),
          statPill('Trades', health.tradesCount)),
        health.abilityCatalog ? h('div', { class: 'muted', style: { fontSize: '13px' }, text: health.abilityCatalog }) : null,
        health.needsRomfsSidecar ? h('div', { class: 'notice', text: 'Oversized 3DS RomFS (>2 GB): saving a .cxi will also write a matching .romfs sidecar required by emulators.' }) : null,
        S.info && g.threeDs && !S.info.threeDsReady ? h('div', { class: 'notice bad', text: 'This is a 3DS game and this run of the program has less than 4 GB of memory. Use the launcher, or start it with -Xmx6g, before randomizing.' }) : null,
        h('div', { class: 'row wrap', style: { marginTop: 'auto' } },
          h('button', { class: 'btn', onclick: () => nativeBrowse({ mode: 'open', filter: 'rom', startDir: g.path.replace(/[\\/][^\\/]*$/, ''), title: 'Choose a game', onPick: (p) => loadRom(p) }) }, icon('folder'), 'Choose another game'),
          h('button', { class: 'btn', type: 'button', onclick: () => openPatchDialog(g.path.replace(/[\\/][^\\/]*$/, '')) }, 'Patch a ROM'),
          h('button', { class: 'btn primary', onclick: () => go('rand'), text: 'Continue to the randomizer →' })),
      )),
  );
}

// Added (03/12/2026): built-in ROM patcher dialog (.xdelta, .vcdiff, .ips, .bps).
function openPatchDialog(startDir) {
  const baseIn = h('input', { type: 'text', placeholder: 'Base ROM file (your original clean game)', 'aria-label': 'Base ROM file' });
  const patchIn = h('input', { type: 'text', placeholder: 'Patch file (.xdelta, .vcdiff, .ips or .bps)', 'aria-label': 'Patch file' });
  const outIn = h('input', { type: 'text', placeholder: 'Leave blank to save next to the base ROM', 'aria-label': 'Patched ROM output path' });
  const skipCheck = h('input', { type: 'checkbox', 'aria-label': 'Skip source checksum check' });
  const autoLoad = h('input', { type: 'checkbox', checked: true, 'aria-label': 'Load the patched ROM automatically' });
  const status = h('div', { class: 'muted', style: { fontSize: '13.5px' } });
  const suggestOut = () => {
    const b = baseIn.value.trim();
    const p = patchIn.value.trim();
    if (!b || !p || outIn.dataset.manual) return;
    const dot = b.lastIndexOf('.');
    const ext = dot >= 0 ? b.slice(dot) : '.nds';
    const dir = b.replace(/[\\/][^\\/]*$/, '');
    const sep = b.includes('\\') ? '\\' : '/';
    const pName = p.split(/[\\/]/).pop().replace(/\.[^.]+$/, '');
    outIn.value = (dir && dir !== b ? dir + sep : '') + pName + ext;
  };
  outIn.addEventListener('input', () => { outIn.dataset.manual = outIn.value.trim() ? '1' : ''; });
  baseIn.addEventListener('input', suggestOut);
  patchIn.addEventListener('input', suggestOut);

  const runBtn = h('button', { class: 'btn primary', type: 'button', text: 'Apply patch' });
  const body = h('div', { class: 'stack', style: { gap: '12px' } },
    h('div', { class: 'muted', style: { fontSize: '14px' }, text: 'Apply a ROM hack patch (.xdelta, .vcdiff, .ips or .bps) onto your clean base ROM. Your original ROM is never modified.' }),
    h('div', { class: 'stack', style: { gap: '4px' } },
      h('label', { class: 'muted', style: { fontSize: '13px' }, text: 'Base ROM' }),
      h('div', { class: 'row' }, baseIn, h('button', { class: 'btn', type: 'button', onclick: () => nativeBrowse({ mode: 'open', filter: 'rom', startDir: startDir || '', title: 'Choose the base ROM', onPick: (p) => { baseIn.value = p; suggestOut(); } }), text: 'Browse' }))),
    h('div', { class: 'stack', style: { gap: '4px' } },
      h('label', { class: 'muted', style: { fontSize: '13px' }, text: 'Patch file' }),
      h('div', { class: 'row' }, patchIn, h('button', { class: 'btn', type: 'button', onclick: () => nativeBrowse({ mode: 'open', filter: 'patch', startDir: (baseIn.value ? baseIn.value.replace(/[\\/][^\\/]*$/, '') : startDir) || '', title: 'Choose the patch file', onPick: (p) => { patchIn.value = p; suggestOut(); } }), text: 'Browse' }))),
    h('div', { class: 'stack', style: { gap: '4px' } },
      h('label', { class: 'muted', style: { fontSize: '13px' }, text: 'Output ROM' }),
      h('div', { class: 'row' }, outIn, h('button', { class: 'btn', type: 'button', onclick: () => nativeBrowse({ mode: 'save', filter: 'rom', startDir: (baseIn.value ? baseIn.value.replace(/[\\/][^\\/]*$/, '') : startDir) || '', title: 'Save patched ROM as', onPick: (p) => { outIn.value = p; outIn.dataset.manual = '1'; } }), text: 'Browse' }))),
    h('label', { class: 'row', style: { gap: '8px', cursor: 'pointer', fontSize: '13.5px' } }, autoLoad, h('span', { text: 'Load the patched game into the randomizer right away' })),
    h('label', { class: 'row', style: { gap: '8px', cursor: 'pointer', fontSize: '13.5px' } }, skipCheck, h('span', { class: 'muted', text: 'Skip checksum verification (only if a decrypted NDS dump fails checksum)' })),
    status,
    h('div', { class: 'row', style: { justifyContent: 'flex-end', gap: '8px' } }, runBtn));

  const handle = openModal({ title: 'Patch a ROM', body });
  runBtn.onclick = async () => {
    const basePath = baseIn.value.trim();
    const patchPath = patchIn.value.trim();
    if (!basePath || !patchPath) { toast('Choose both a base ROM and a patch file first.', 'bad'); return; }
    runBtn.disabled = true;
    status.textContent = 'Applying patch…';
    try {
      const r = await api('/api/patch', { basePath, patchPath, outputPath: outIn.value.trim(), skipChecksum: skipCheck.checked });
      if (r.warnings && r.warnings.length) toast(r.warnings.join(' '), 'warn', 8000);
      toast('Patched ROM written (' + r.format + '): ' + r.outputPath.split(/[\\/]/).pop(), 'ok', 6000);
      handle.close();
      if (autoLoad.checked) await loadRom(r.outputPath);
    } catch (e) {
      status.textContent = e.message;
      toast(e.message, 'bad', 9000);
    } finally {
      runBtn.disabled = false;
    }
  };
}

async function loadRom(path) {
  if (!path) { toast('Type or choose the path of a game first.', 'bad'); return; }
  const root = $('#view-game');
  root.replaceChildren(h('div', { class: 'card stack', style: { alignItems: 'center', padding: '60px 20px' } }, h('div', { class: 'big-number', text: 'Reading the game…' }), h('div', { class: 'progress', style: { width: '260px' } }, h('i')), h('div', { class: 'muted', text: 'Big 3DS games can take half a minute.' })));
  try {
    const r = await api('/api/rom', { path });
    S.rom = r.game;
    const [schema, items, species, moves, abilities, evo, prog] = await Promise.all([api('/api/schema'), api('/api/items'), api('/api/species'), api('/api/moves'), api('/api/abilities'), api('/api/evolution-types'), api('/api/trainer-progress').catch(() => ({ items: [] }))]);
    S.schema = schema; S.items = items.items; S.species = species.items; S.moves = moves.items; S.abilities = abilities.items || []; S.evoTypes = evo.items; S.progress = prog.items || [];
    // Added (11/10/2026, web UI feedback item 17): Locke and Soft-locke do not belong to any upstream settings
    // panel (they touch both items and Pokemon Center behaviour), so unlike every other YAO feature this one
    // gets a section of its own rather than a spot inside an existing one. The server's schema only describes
    // upstream Settings fields, so this section is added purely on the client with no native groups of its own;
    // yaoCardsForSection() below fills it with the Locke card.
    S.schema.sections.push({ id: 'gamemodes', title: 'Game Modes', groups: [] });
    // Added (12/10/2026, web UI feedback round 3): "Every Pokemon is fully evolved by level" used to be a slider
    // that only worked while "Make Evolutions Easier" was ticked. It changes the game's evolution levels for
    // everyone (rivals and every other trainer included, not only the player's Pokemon), so it now stands on its
    // own as a YAO control (fullEvoCard) and the native slider is hidden to avoid two controls for one thing.
    S.schema.hiddenFields = (S.schema.hiddenFields || []).concat(['makeEvolutionsEasierLvl']);
    buildDefaults();
    restore();
    S.run.output = '';
    const recent = (() => { try { return JSON.parse(safeStorage('get', 'yao.recent') || '[]'); } catch (e) { return []; } })().filter((p) => p !== path);
    recent.unshift(path); safeStorage('set', 'yao.recent', JSON.stringify(recent.slice(0, 6)));
    enableSteps();
    renderGame();
    toast('Game loaded: ' + (S.rom.name || path.split(/[\\/]/).pop()), 'ok');
  } catch (e) {
    S.rom = null; enableSteps(); renderGame();
    toast(e.message, 'bad', 9000);
    const inp = $('input[type=text]', $('#view-game')); if (inp) { inp.value = path; showPathEnd(inp); }
  }
}

function buildDefaults() {
  S.defaults = {}; S.values = {};
  for (const sec of S.schema.sections) for (const g of sec.groups) for (const f of [g.main, ...g.fields]) {
    if (f && f.key) { S.defaults[f.key] = JSON.parse(JSON.stringify(f.default === undefined ? null : f.default)); S.values[f.key] = JSON.parse(JSON.stringify(S.defaults[f.key])); }
  }
  S.yao = defaultYao();
}

// ------------------------------------------------------------------ view 2: randomizer
// Redesigned (11/10/2026, task 5): the previous four presets never touched any of this fork's own features
// (shiny chance, Locke, mega finale, egg boxes, custom/protected shop items, the stat editors), so they read
// as a plain copy of the original randomizer's own presets rather than something that shows what this fork
// adds. "Nuzlocke-ready" and "Shiny hunt" are new and lean on YAO features specifically; the other four keep
// their original spirit, with "Total chaos" now also ending every trainer battle in a Mega Evolution. Every
// `values` key is a native Settings field (same as before); `yao` keys match YaoSettings/defaultYao() above,
// and are shallow-merged onto a fresh defaultYao() by applyPreset() so a preset never half-applies leftover
// YAO state from whatever was configured before it.
const PRESETS = {
  reset: { label: 'Reset everything', hint: 'All options, including this fork\'s own features, back to unchanged.', values: {} },
  gentle: { label: 'Gentle', hint: 'Wild Pokemon, trainers and starters change, at a similar strength to the original.', values: { startersMod: 'RANDOM_BASIC', randomizeWildPokemon: true, similarStrengthEncounters: true, trainersMod: 'RANDOM', trainersUsePokemonOfSimilarStrength: true, rivalCarriesStarterThroughout: true, staticPokemonMod: 'SIMILAR_STRENGTH' } },
  classic: { label: 'Classic random', hint: 'The usual randomizer run: Pokemon, types, abilities, moves, TMs, trainers and items.', values: { startersMod: 'COMPLETELY_RANDOM', speciesTypesMod: 'RANDOM_FOLLOW_EVOLUTIONS', abilitiesMod: 'RANDOMIZE', movesetsMod: 'RANDOM_PREFER_SAME_TYPE', trainersMod: 'RANDOM', trainersUsePokemonOfSimilarStrength: true, randomizeWildPokemon: true, similarStrengthEncounters: true, staticPokemonMod: 'RANDOM_MATCHING', tmsMod: 'RANDOM', tmsHmsCompatibilityMod: 'RANDOM_PREFER_TYPE', moveTutorMovesMod: 'RANDOM', fieldItemsMod: 'SHUFFLE', pickupItemsMod: 'RANDOM' } },
  chaos: { label: 'Total chaos', hint: 'Everything random, including base stats, evolutions, type effectiveness, and a Mega Evolution to end every trainer\'s last Pokemon.', values: { startersMod: 'COMPLETELY_RANDOM', baseStatisticsMod: 'RANDOM', speciesTypesMod: 'COMPLETELY_RANDOM', abilitiesMod: 'RANDOMIZE', evolutionsMod: 'RANDOM', movesetsMod: 'COMPLETELY_RANDOM', trainersMod: 'RANDOM', randomizeWildPokemon: true, staticPokemonMod: 'COMPLETELY_RANDOM', tmsMod: 'RANDOM', tmsHmsCompatibilityMod: 'COMPLETELY_RANDOM', moveTutorMovesMod: 'RANDOM', fieldItemsMod: 'RANDOM', shopItemsMod: 'RANDOM', pickupItemsMod: 'RANDOM', typeEffectivenessMod: 'RANDOM' }, yao: { megaFinale: { everyone: true, replace: true } } },
  nuzlocke: { label: 'Nuzlocke-ready', hint: 'Soft-locke mode (fainted Pokemon can\'t be revived at a Pokemon Center), similar-strength trainers and wild encounters for a fair run, and the regular shops kept as they are.', values: { startersMod: 'RANDOM_BASIC', randomizeWildPokemon: true, similarStrengthEncounters: true, trainersMod: 'RANDOM', trainersUsePokemonOfSimilarStrength: true, rivalCarriesStarterThroughout: true, staticPokemonMod: 'SIMILAR_STRENGTH' }, yao: { locke: 'soft' } },
  shinyhunt: { label: 'Shiny hunt', hint: 'A high real shiny chance (about 1 Pokemon in 7, wild, static, gift, egg and trainer alike) with the rest of the game left original, so a shiny genuinely stands out.', values: {}, yao: { shinyPercent: 15 } },
};

function applyPreset(key) {
  const p = PRESETS[key];
  for (const k of Object.keys(S.defaults)) S.values[k] = JSON.parse(JSON.stringify(S.defaults[k]));
  for (const [k, v] of Object.entries(p.values)) if (k in S.defaults) S.values[k] = v;
  // Reset every YAO feature to its default first, then apply only what this preset asks for, so a preset
  // never leaves behind leftover shiny/Locke/mega/etc state from whatever was configured before it. Nested
  // objects (eggBox, evolutionScale, playerSprites) are shallow-merged rather than replaced outright, so a
  // preset only needs to name the sub-keys it actually cares about.
  const freshYao = defaultYao();
  if (p.yao) {
    for (const [k, v] of Object.entries(p.yao)) {
      if (v && typeof v === 'object' && !Array.isArray(v) && freshYao[k] && typeof freshYao[k] === 'object') {
        Object.assign(freshYao[k], v);
      } else {
        freshYao[k] = v;
      }
    }
  }
  S.yao = freshYao;
  persist(); renderRandomizer();
  toast('Preset applied: ' + p.label, 'ok');
}

function groupOn(g) {
  if (!g.main) return true;
  const v = S.values[g.main.key];
  if (g.main.type === 'bool') return !!v;
  if (g.main.type === 'enum') return v !== g.main.options[0].value;
  return true;
}

function matches(f, q) {
  if (!q) return true;
  const text = ((f.label || '') + ' ' + (f.tooltip || '') + ' ' + (f.options ? f.options.map((o) => o.label).join(' ') : '')).toLowerCase();
  return q.split(/\s+/).every((w) => text.includes(w));
}

function hl(text, q) {
  if (!q || !text) return text;
  const words = q.split(/\s+/).filter(Boolean).map((w) => w.replace(/[.*+?^${}()|[\]\\]/g, '\\$&'));
  if (!words.length) return text;
  const re = new RegExp('(' + words.join('|') + ')', 'ig');
  const out = document.createDocumentFragment();
  let last = 0; let m;
  while ((m = re.exec(text))) { out.append(text.slice(last, m.index), h('mark', { text: m[0] })); last = m.index + m[0].length; if (m[0].length === 0) re.lastIndex++; }
  out.append(text.slice(last));
  return out;
}

function setVal(key, v, rerenderGroup) {
  S.values[key] = v; persist();
  if (rerenderGroup) rerenderGroup();
  // the shop item count card depends on the Shops option (15/10/2026)
  if (key === 'shopItemsMod' && S.view === 'rand') renderRandomizerContent();
  if (key === 'trainersLevelModified' || key === 'trainersLevelModifier') S.refreshMegaLevel?.();
  updateSideCounts();
}

// Added 24/10/2026: the global control replaces the four individual battle-level percentages.
const INDIVIDUAL_LEVEL_FLAGS = ['trainersLevelModified', 'wildLevelsModified', 'staticLevelModified', 'totemLevelsModified'];
const INDIVIDUAL_LEVEL_FIELDS = new Set([...INDIVIDUAL_LEVEL_FLAGS, 'trainersLevelModifier', 'wildLevelModifier', 'staticLevelModifier', 'totemLevelModifier']);
function globalLevelsOn() {
  if (!S.yao) return false;
  const m = S.yao.levelModifierMode || 'percent';
  return !!S.yao._levelOn
    || m === 'target_league'
    || (m === 'hard_caps' && Array.isArray(S.yao.levelCustomCaps) && S.yao.levelCustomCaps.length > 0)
    || (m === 'flat' && (S.yao.levelFlatDelta || 0) !== 0)
    || (m === 'percent' && (S.yao.levelModifier || 0) !== 0);
}
function vanillaLeagueAnchorGlobal() {
  const bosses = (S.progress || []);
  let minChamp = Infinity, maxFirstLeague = 0, bossAny = 0;
  bosses.forEach((b) => {
    const nm = String(b.name || '').toLowerCase();
    if (b.tier === 'league') {
      if ((nm.includes('champion') || nm.includes('campe')) && b.level >= 20 && b.level < minChamp) minChamp = b.level;
      if (b.level <= 80 && b.level > maxFirstLeague) maxFirstLeague = b.level;
    }
    if ((b.tier === 'gym' || b.tier === 'boss' || b.tier === 'evil' || b.tier === 'league') && b.level <= 80 && b.level > bossAny) bossAny = b.level;
  });
  if (minChamp !== Infinity) return minChamp;
  if (maxFirstLeague >= 20) return maxFirstLeague;
  if (bossAny >= 20) return bossAny;
  return 60;
}
function vanillaHardCapsGlobal() {
  const romName = String(S.rom?.name || '').toLowerCase();
  if (romName.includes('boundless')) return [14, 20, 27, 33, 37, 44, 53, 57, 74];
  const gyms = (S.progress || []).filter((b) => b.tier === 'gym').map((b) => b.level).sort((a, b) => a - b);
  const uniq = [];
  gyms.forEach((lv) => { if (!uniq.length || lv > uniq[uniq.length - 1]) uniq.push(lv); });
  const ch = vanillaLeagueAnchorGlobal();
  if (ch >= 20 && (!uniq.length || ch > uniq[uniq.length - 1])) uniq.push(ch);
  return uniq.length ? uniq : [14, 20, 26, 32, 38, 44, 50, 56, 65];
}
function gymMilestoneBaseLevel(gym) {
  if (!gym || gym <= 0) return 5;
  const caps = vanillaHardCapsGlobal();
  if (gym - 1 < caps.length) return Math.max(5, caps[gym - 1]);
  const def = [5, 14, 20, 26, 32, 38, 44, 50, 56];
  return def[Math.min(gym, def.length - 1)];
}
function scaleLevelGlobal(level) {
  const lv = clamp(level, 1, 100);
  if (!globalLevelsOn()) return lv;
  const y = S.yao;
  const m = y.levelModifierMode || 'percent';
  if (m === 'target_league') {
    if (lv <= 5) return lv;
    const a = clamp(vanillaLeagueAnchorGlobal(), 20, 99);
    const tgt = clamp(y.levelTargetLeague ?? 85, 30, 100);
    if (lv <= a) {
      const t = (lv - 5) / (a - 5);
      const exp = y.levelCurveShape === 'steep' ? 0.7 : y.levelCurveShape === 'balanced' ? 1.0 : 1.5;
      return clamp(Math.round(lv + (tgt - a) * Math.pow(t, exp)), 1, 100);
    }
    const u = (lv - a) / Math.max(1, 100 - a);
    return clamp(Math.round(tgt + u * (100 - tgt)), 1, 100);
  }
  if (m === 'flat') return clamp(lv + (y.levelFlatDelta || 0), 1, 100);
  return clamp(Math.round(lv * (1 + (y.levelModifier || 0) / 100)), 1, 100);
}
function fmtScaledLv(baseLv) {
  const sc = scaleLevelGlobal(baseLv);
  return (globalLevelsOn() && sc !== baseLv) ? ('Lv ' + sc + ' (base ' + baseLv + ')') : ('Lv ' + baseLv);
}
function unscaleLevelGlobal(scaledLv) {
  const target = clamp(scaledLv, 1, 100);
  if (!globalLevelsOn()) return target;
  let lo = 1, hi = 100;
  while (lo < hi) {
    const mid = (lo + hi) >> 1;
    if (scaleLevelGlobal(mid) < target) lo = mid + 1;
    else hi = mid;
  }
  return lo;
}
function gymContextLabel(scaledLv) {
  const caps = vanillaHardCapsGlobal().map(scaleLevelGlobal);
  if (!caps.length) return '';
  const gymCount = Math.max(1, caps.length - 1);
  if (scaledLv < caps[0]) return 'Before Gym 1';
  if (scaledLv >= caps[caps.length - 1]) return 'At League / Endgame';
  for (let i = 0; i < gymCount; i++) {
    if (scaledLv === caps[i]) return 'At Gym ' + (i + 1);
    if (scaledLv > caps[i] && scaledLv < caps[i + 1]) {
      return i + 1 < gymCount ? ('After Gym ' + (i + 1) + ' / Before Gym ' + (i + 2)) : ('After Gym ' + (i + 1) + ' / Before League');
    }
  }
  return 'At League / Endgame';
}
const BST_EXAMPLES = [
  [195, 'Caterpie / Sunkern'],
  [250, 'Magikarp / Zigzagoon'],
  [280, 'Ralts / Gastly'],
  [310, 'Charmander / Bulbasaur'],
  [350, 'Ivysaur / Bagon'],
  [370, 'Eevee / Vulpix'],
  [405, 'Wartortle / Haunter'],
  [420, 'Gabite / Kadabra'],
  [440, 'Zweilous / Murkrow'],
  [460, 'Scyther / Absol'],
  [490, 'Rhydon / Miltank'],
  [510, 'Aerodactyl / Gengar'],
  [525, 'Lucario / Milotic'],
  [540, 'Gyarados / Snorlax'],
  [555, 'Arcanine / Lapras'],
  [570, 'Volcarona / Togekiss'],
  [585, 'Archeops / Florges'],
  [600, 'Dragonite / Garchomp'],
  [615, 'Slaking / Regigigas'],
  [680, 'Mewtwo / Rayquaza'],
];
function bstExampleFor(bst) {
  if (!bst || bst <= 0) return 'Any';
  if (bst >= 9999) return 'Dragonite / Mewtwo';
  let best = BST_EXAMPLES[0], bestDiff = Math.abs(bst - best[0]);
  for (const entry of BST_EXAMPLES) {
    const d = Math.abs(bst - entry[0]);
    if (d < bestDiff) { best = entry; bestDiff = d; }
  }
  return best[1];
}
function globalOverridesField(f) { return globalLevelsOn() && INDIVIDUAL_LEVEL_FIELDS.has(f.key); }
function clearIndividualLevelFlags() { INDIVIDUAL_LEVEL_FLAGS.forEach(key => { S.values[key] = false; }); }

function fieldLabel(f, q) {
  const title = h('span', { class: 't' }, hl(f.label || f.key, q));
  const label = globalOverridesField(f) ? h('div', null, title,
    h('div', { class: 'faint', style: { color: 'var(--warn, #f59e0b)', fontSize: '12.5px' }, text: 'Blocked because Overall level modifier is already set (in General).' })) : title;
  return h('div', { class: 'name' }, label, infoButton(f.tooltip, wikiForKey(f.key)));
}

function segControl(options, value, onChange, tipsOn, disabled) {
  const seg = h('div', { class: 'seg', role: 'radiogroup' });
  options.forEach((o) => {
    const b = h('button', { type: 'button', role: 'radio', 'aria-checked': String(o.value === value), class: o.value === value ? 'on' : '', text: o.label, disabled: !!disabled });
    if (o.tooltip && tipsOn !== false) { b.addEventListener('mouseenter', () => showTip(b, o.tooltip)); b.addEventListener('mouseleave', hideTip); }
    b.addEventListener('click', () => { onChange(o.value); });
    seg.append(b);
  });
  return seg;
}

// Added (11/10/2026, web UI feedback item 27): SettingsSchema.java carries an optional "dependsOn" (the key of
// another bool field in the same group) through from settings-meta.json. A field with no effect while its
// parent is off (e.g. "Force % of Good Damaging Moves" and the percentage slider under it) used to stay fully
// interactive even then, implying it was doing something when it was not. Every renderField branch below
// disables its control and dims the row when this returns false; rerenderGroup already re-runs this on every
// change, including a parent toggle, since setVal re-draws the whole group.
function fieldEnabled(f) {
  if (globalOverridesField(f)) return false;
  // dependsOnValue (13/10/2026): the parent is a drop-down and this field only matters for one of its choices.
  if (f.dependsOn && f.dependsOnValue !== undefined) return S.values[f.dependsOn] === f.dependsOnValue;
  return !f.dependsOn || !!S.values[f.dependsOn];
}

// Added (12/10/2026, web UI feedback round 3): a drop-down hides its choices, so nothing explained what each one
// does (the trainer Pokemon mode was the example). Under every drop-down this shows what the CURRENT choice
// does, plus a collapsible "what does each option do?" list of all of them, taken from the options' own
// tooltips in settings-meta.json (segmented controls already show theirs on hover).
function optionHelp(options, value) {
  const withTip = options.filter((o) => o.tooltip);
  if (!withTip.length) return null;
  const cur = options.find((o) => o.value === value) || options[0];
  return h('div', { class: 'option-help' },
    cur && cur.tooltip ? h('div', { class: 'faint', style: { fontSize: '13px', whiteSpace: 'pre-line' } }, cur.label ? h('b', { text: cur.label }) : null, cur.label ? ': ' : '', h('span', { text: cur.tooltip })) : null,
    h('details', null, h('summary', { text: 'What does each option do?' }),
      h('ul', null, ...options.map((o) => h('li', null, h('b', { text: o.label || '(custom)' }), o.tooltip ? h('span', null, ' ', h('span', { text: o.tooltip })) : h('span', { class: 'faint', text: ' (no extra detail)' }))))));
}

function renderField(f, q, rerenderGroup) {
  const t = f.type;
  const enabled = fieldEnabled(f);
  const depClass = enabled ? '' : ' dep-off';
  if (t === 'bool') {
    const input = h('input', { type: 'checkbox', 'aria-label': f.label || f.key, disabled: !enabled });
    input.checked = !!S.values[f.key];
    input.addEventListener('change', () => setVal(f.key, input.checked, rerenderGroup));
    return h('div', { class: 'opt' + depClass }, fieldLabel(f, q), h('label', { class: 'switch' }, input, h('span', { class: 'track' }), h('span', { class: 'thumb' })));
  }
  if (t === 'enum') {
    const options = f.options;
    let ctl;
    if (options.length <= 4) ctl = segControl(options, S.values[f.key], (v) => setVal(f.key, v, rerenderGroup), true, !enabled);
    else {
      ctl = h('select', { 'aria-label': f.label || f.key, style: { maxWidth: '320px' }, disabled: !enabled }, options.map((o) => h('option', { value: o.value, text: o.label })));
      ctl.value = S.values[f.key] ?? options[0].value;
      ctl.addEventListener('change', () => setVal(f.key, ctl.value, rerenderGroup));
    }
    const help = options.length > 4 ? optionHelp(options, S.values[f.key]) : null;
    return h('div', { class: 'opt' + depClass + ((help || (options.length <= 4 && options.some((o) => o.label.length > 18))) ? ' stacked' : '') }, fieldLabel(f, q), ctl, help);
  }
  if (t === 'int') {
    const out = h('output', { text: S.values[f.key] });
    const input = h('input', { type: 'range', min: f.min, max: f.max, step: f.step || 1, value: S.values[f.key], 'aria-label': f.label || f.key, disabled: !enabled });
    const fill = () => input.style.setProperty('--fill', ((input.value - f.min) / Math.max(1, f.max - f.min) * 100) + '%');
    fill();
    input.addEventListener('input', () => { out.textContent = input.value; fill(); S.values[f.key] = Number(input.value); persist(); if (f.key === 'trainersLevelModifier') S.refreshMegaLevel?.(); updateSideCounts(); });
    return h('div', { class: 'opt stacked' + depClass }, fieldLabel(f, q), h('div', { class: 'range' }, input, out));
  }
  // Changed from a drag slider to a segmented picker (11/10/2026, style polish item 4.1): a generation number
  // like "6" or "7" is a handful of named options, not a continuous range, so this reuses the same segControl()
  // already used for small enum choices rather than a range input.
  if (t === 'genPicker') {
    const options = f.options.map((g) => ({ value: g, label: 'Gen ' + g }));
    const ctl = segControl(options, S.values[f.key], (v) => setVal(f.key, Number(v), rerenderGroup), false, !enabled);
    return h('div', { class: 'opt' + depClass }, fieldLabel(f, q), ctl);
  }
  if (t === 'genRestrictions') return renderGens(f, q, rerenderGroup);
  if (t === 'customStarters') return renderStarters(f, q);
  if (t === 'miscTweaks') return renderTweaks(f, q);
  if (t === 'battleStyle') return renderBattleStyle(f, q);
  return h('div');
}

function renderGens(f, q) {
  const v = S.values[f.key];
  const box = h('div', { class: 'row wrap' });
  const draw = () => {
    box.replaceChildren(...v.gens.map((on, i) => {
      const supported = i + 1 <= 7;
      return h('button', { class: 'chip' + (on ? ' on' : ''), type: 'button', disabled: !supported, text: 'Gen ' + (i + 1), onclick: () => {
        v.gens[i] = !v.gens[i];
        if (!v.gens.some(Boolean)) { v.gens[i] = true; toast('At least one generation has to stay selected.', 'bad'); }
        S.values[f.key] = v; persist(); draw(); updateSideCounts();
      } });
    }), h('label', { class: 'row', style: { marginLeft: '10px' } }, h('span', { class: 'muted', text: 'Include evolutionary relatives' }), (() => {
      const input = h('input', { type: 'checkbox' }); input.checked = v.relatives;
      input.addEventListener('change', () => { v.relatives = input.checked; S.values[f.key] = v; persist(); });
      return h('span', { class: 'switch' }, input, h('span', { class: 'track' }), h('span', { class: 'thumb' }));
    })()));
  };
  draw();
  return h('div', { class: 'opt stacked' }, fieldLabel(f, q), box);
}

function renderStarters(f, q) {
  const v = S.values[f.key];
  const row = h('div', { class: 'grid three' });
  const draw = () => {
    row.replaceChildren(...v.map((n, i) => speciesButton(n, (num) => { v[i] = num; S.values[f.key] = v; persist(); draw(); }, 'Starter ' + (i + 1))));
  };
  draw();
  return h('div', { class: 'opt stacked' }, fieldLabel(f, q), row);
}

function renderTweaks(f, q) {
  const wrap = h('div', { class: 'stack', style: { gap: '2px' } });
  if (!f.tweaks.length) { wrap.append(h('div', { class: 'muted', text: 'This game has no extra tweaks.' })); }
  f.tweaks.forEach((tw) => {
    const input = h('input', { type: 'checkbox', 'aria-label': tw.label });
    input.checked = (S.values[f.key] || []).includes(tw.id);
    input.addEventListener('change', () => {
      const set = new Set(S.values[f.key] || []);
      if (input.checked) set.add(tw.id); else set.delete(tw.id);
      S.values[f.key] = Array.from(set); persist(); updateSideCounts();
    });
    if (q && !((tw.label || '') + ' ' + (tw.tooltip || '')).toLowerCase().includes(q)) return;
    wrap.append(h('div', { class: 'opt' }, h('div', { class: 'name' }, h('span', { class: 't' }, hl(tw.label, q)), infoButton(tw.tooltip)), h('label', { class: 'switch' }, input, h('span', { class: 'track' }), h('span', { class: 'thumb' }))));
  });
  return wrap;
}

function renderBattleStyle(f, q) {
  const v = S.values[f.key];
  const box = h('div', { class: 'row wrap' });
  const draw = () => {
    box.replaceChildren(segControl(f.mods, v.mod, (m) => { v.mod = m; S.values[f.key] = v; persist(); draw(); updateSideCounts(); }));
    if (v.mod === 'SINGLE_STYLE') box.append(segControl(f.styles, v.style, (s) => { v.style = s; S.values[f.key] = v; persist(); draw(); }));
  };
  draw();
  return h('div', { class: 'opt stacked' }, fieldLabel(f, q), box);
}

// Added (12/10/2026, web UI feedback round 3): "Movesets, items and variety" was one flat list of twelve
// switches where "Boss Trainers / Important Trainers / Regular Trainers" repeated three times with nothing to
// say which belonged to moves, held items or type variety, and "Levels and extra Pokemon" mixed three unrelated
// ideas. Both groups are now split into titled blocks that each say in one sentence what they change in the game,
// with the three trainer tiers shown side by side and a plain-language "currently" line. Every control is still
// the same native setting (same keys, same values), so nothing about saving or running changed. Search results
// keep the plain flat list.
const TIER_LEGEND = [
  ['Boss', 'Gym leaders, Kahunas, team leaders, the Elite Four and Champions.'],
  ['Important', 'Rivals and friends, team admins and other key story battles (for example Colress in Black 2 and Sycamore in X and Y).'],
  ['Regular', 'Every other trainer.'],
];
const SUBGROUPS = {
  trainermoves: {
    intro: true,
    blocks: [
      { title: 'Better trainer movesets', desc: 'Build synergistic 4-move sets (STAB, ability, and stat biases) for each trainer tier you turn on.',
        info: 'For each enabled trainer tier, builds the pool of moves the Pokemon can learn at its level and picks 4 synergistic moves (STAB, ability, and stat biases).',
        tiers: ['betterBossTrainerMovesets', 'betterImportantTrainerMovesets', 'betterRegularTrainerMovesets'],
        yaoTogglesTitle: 'Moveset tuning',
        yaoToggles: [
          ['movesetsMatchStats', 'Match Physical, Special and Mixed stats', 'Physical attackers (Attack >= 1.25x Sp. Atk) stick to physical attacks, special attackers to special attacks, and mixed attackers keep both (when at least 2 matching moves exist). Ramps smoothly from the start level over +20 levels.'],
          ['movesetsDropWeakLate', 'Drop low-power moves in later stages', 'Removes weak filler moves below the active stage floor whenever at least 4 stronger attacks remain. Ramps smoothly from the start level over +20 levels.'],
          ['movesetsAllowStatus', 'Allow status moves (max 2, min 2 attacks)', 'On: trainers can carry up to 2 status moves (e.g. Swords Dance, Spore) while always keeping at least 2 attacks. Off: attacking moves only whenever possible.'],
        ] },
      { title: 'Power floor & ceiling curve', desc: 'Cap overpowered early moves (counting all hits of multi-hit & always-crit moves) and raise the late-game floor independently of Better movesets.',
        info: 'Progressively interpolates attacking power across every level from early routes to the League (counting all hits of multi-hit moves like Triple Axel = 120 and always-crit moves x1.5), auto-scaled with your Overall level modifier.',
        movesetCurve: true },
      { title: 'Held items', desc: 'Trainer Pokemon get a held item in battle (or a different one than before). Turn on the tiers you want, then narrow down what kind of items they may get.',
        tiers: ['randomizeHeldItemsForBossTrainerPokemon', 'randomizeHeldItemsForImportantTrainerPokemon', 'randomizeHeldItemsForRegularTrainerPokemon'],
        extrasTitle: 'Item filters',
        extras: [
          ['consumableItemsOnlyForTrainerPokemon', 'Only items that are used up (berries and the like), never items that stay equipped.'],
          ['sensibleItemsOnlyForTrainerPokemon', 'Only items that suit the Pokemon, chosen from its species and moves instead of at random.'],
          ['highestLevelOnlyGetsItemsForTrainerPokemon', 'Only the highest-level Pokemon on each trainer\'s team gets an item.'],
        ] },
      { title: 'Type variety', desc: 'A trainer will not use two Pokemon of the same type on one team. Ignored for trainers that have a type theme.',
        tiers: ['diverseTypesForBossTrainers', 'diverseTypesForImportantTrainers', 'diverseTypesForRegularTrainers'] },
    ],
  },
  trainerlevels: {
    blocks: [
      { title: 'Battle level', desc: 'Raise or lower the level every trainer Pokemon fights at, by a percentage.', keys: ['trainersLevelModified', 'trainersLevelModifier'] },
      { title: 'Evolution', desc: 'Make trainer Pokemon (including rivals and bosses) evolved as far as their level allows. Also follows "Every Pokemon is fully evolved by level X" in the Pokemon tab. Never changes battle levels.', keys: ['trainersEvolveTheirPokemon', 'trainersEvolutionLevelModifier'] },
      { title: 'Extra Pokemon', desc: 'Add more Pokemon to teams, per tier. Very long teams can mean long fights with no chance to heal, so keep an eye on gauntlet battles.',
        keys: ['additionalBossTrainerPokemon', 'additionalImportantTrainerPokemon', 'additionalRegularTrainerPokemon', 'eliteFourUniquePokemonNumber'] },
    ],
  },
};

function renderSubgroups(g, rerender) {
  const cfg = SUBGROUPS[g.id];
  const fieldByKey = (k) => g.fields.find((f) => f.key === k && !isHiddenField(f.key));
  const tierNames = ['Boss', 'Important', 'Regular'];
  const body = h('div', { class: 'stack', style: { gap: '18px' } });
  if (cfg.intro) {
    body.append(h('div', { class: 'tier-legend' }, ...TIER_LEGEND.map(([name, text]) => h('div', null, h('b', { text: name }), ' ' + text))));
  }
  for (const block of cfg.blocks) {
    const titleRow = block.info
      ? h('div', { class: 'row', style: { gap: '6px', alignItems: 'center' } }, h('h4', { style: { margin: '0' }, text: block.title }), infoButton(block.info))
      : h('h4', { text: block.title });
    const el = h('div', { class: 'subblock stack', style: { gap: '10px' } }, h('div', null, titleRow, h('div', { class: 'faint', style: { fontSize: '13px' }, text: block.desc })));
    if (block.movesetCurve) {
      const curveBox = h('div', { class: 'stack', style: { gap: '10px' } });
      const CURVE_MODES = [
        { value: 'off', label: 'Off' },
        { value: 'gentle', label: 'Gentle' },
        { value: 'balanced', label: 'Balanced' },
        { value: 'challenging', label: 'Challenging' },
        { value: 'custom', label: 'Custom' },
      ];
      const CURVE_TIERS = [
        ['movesetCurveBoss', 'Boss', 'Apply the power ceiling & floor curve to Gym Leaders, Kahunas, team leaders, Elite Four and Champions.'],
        ['movesetCurveImportant', 'Important', 'Apply the power ceiling & floor curve to rivals, admins, and key story battles.'],
        ['movesetCurveRegular', 'Regular', 'Apply the power ceiling & floor curve to every other route and building trainer.'],
      ];
      const curveBounds = (cm) => {
        if (cm === 'gentle') return [58, 130, 20, 55];
        if (cm === 'challenging') return [75, 165, 35, 75];
        if (cm === 'custom') return [S.yao.movesetEarlyCeiling ?? 64, S.yao.movesetLateCeiling ?? 155, S.yao.movesetEarlyFloor ?? 25, S.yao.movesetLateFloor ?? 65];
        return [64, 155, 25, 65];
      };
      const drawCurve = () => {
        const cm = S.yao.incrementalMovesets === false ? 'off' : (S.yao.movesetCurveMode || 'balanced');
        const [eC, lC, eF, lF] = curveBounds(cm);
        const caps = vanillaHardCapsGlobal();
        const g1Lv = caps[0] || 14;
        const g3Lv = caps[Math.min(2, Math.max(0, caps.length - 2))] || 26;
        const g6Lv = caps[Math.min(5, Math.max(0, caps.length - 2))] || 42;
        const lgLv = caps[caps.length - 1] || vanillaLeagueAnchorGlobal();
        const presetStagesFor = (preset) => {
          const [peC, plC, peF, plF] = curveBounds(preset);
          return [g1Lv, g3Lv, g6Lv, lgLv].map((baseLv) => {
            const tC = clamp((baseLv - 5) / 45, 0, 1);
            const tF = clamp((baseLv - 5) / 40, 0, 1);
            return {
              level: scaleLevelGlobal(baseLv),
              floor: Math.round(peF + (plF - peF) * tF),
              ceiling: Math.round(peC + (plC - peC) * Math.pow(tC, 1.4)),
            };
          });
        };
        if (cm === 'custom' && (!Array.isArray(S.yao.movesetCustomCurve) || !S.yao.movesetCustomCurve.length)) {
          S.yao.movesetCustomCurve = presetStagesFor('balanced');
        }
        const fmtBpRange = (flr, ceil) => {
          const noMin = !flr || flr <= 0;
          const noMax = !ceil || ceil >= 9999;
          if (noMin && noMax) return 'Unlimited';
          if (noMax) return flr + '+ BP';
          if (noMin) return 'up to ' + ceil + ' BP';
          return flr + '–' + ceil + ' BP';
        };
        const stagePills = cm === 'custom'
          ? (S.yao.movesetCustomCurve || []).slice().sort((a, b) => a.level - b.level).map((st, idx) => ({
            tag: 'Stage ' + (idx + 1), lv: st.level, flr: st.floor, ceil: st.ceiling,
          }))
          : [
            { tag: 'Early (Gym 1)', baseLv: g1Lv },
            { tag: 'First Evos (Gym 3)', baseLv: g3Lv },
            { tag: 'Final Evos (Gym 6)', baseLv: g6Lv },
            { tag: 'Endgame (League)', baseLv: lgLv },
          ].map(({ tag, baseLv }) => {
            const tC = clamp((baseLv - 5) / 45, 0, 1);
            const tF = clamp((baseLv - 5) / 40, 0, 1);
            return {
              tag, lv: scaleLevelGlobal(baseLv),
              flr: Math.round(eF + (lF - eF) * tF),
              ceil: Math.round(eC + (lC - eC) * Math.pow(tC, 1.4)),
            };
          });
        const milestonePills = cm === 'off' ? null : h('div', { class: 'row wrap', style: { gap: '6px' } },
          ...stagePills.map(({ tag, lv, flr, ceil }) => {
            const lbl = tag + ' · Lv ' + lv + ': ' + fmtBpRange(flr, ceil);
            return h('span', { class: 'pill', style: { fontSize: '11.5px', borderColor: 'rgba(38,230,255,0.35)', color: 'var(--cyan)' }, 'data-no-i18n': true, text: lbl });
          }));
        let customEl = null;
        if (cm === 'custom') {
          const stages = S.yao.movesetCustomCurve;
          const loadPreset = (preset) => {
            S.yao.movesetCustomCurve = presetStagesFor(preset);
            persist(); drawCurve();
          };
          const rowGrid = { display: 'grid', gridTemplateColumns: 'minmax(0, 1.4fr) minmax(0, 1fr) minmax(0, 1fr) 32px', gap: '8px', alignItems: 'center' };
          const hdr = h('div', { style: rowGrid },
            h('span', { class: 'faint', style: { fontSize: '11.5px' }, text: 'Level' }),
            h('span', { class: 'faint', style: { fontSize: '11.5px' }, text: 'Min BP (floor)' }),
            h('span', { class: 'faint', style: { fontSize: '11.5px' }, text: 'Max BP (ceiling)' }),
            h('span'));
          const rows = stages.map((st, idx) => {
            const lvInp = h('input', {
              type: 'number', min: 1, max: 100, value: st.level,
              style: { width: '68px', padding: '5px 7px' },
              onchange: () => {
                st.level = clamp(parseInt(lvInp.value, 10) || st.level, 1, 100);
                stages.sort((a, b) => a.level - b.level);
                persist(); drawCurve();
              },
            });
            const lvCell = h('div', { class: 'row', style: { gap: '6px', alignItems: 'center' } },
              lvInp,
              h('span', { class: 'faint', style: { fontSize: '11.5px' }, 'data-no-i18n': true, text: gymContextLabel(st.level) }));
            const flrInp = h('input', {
              type: 'number', min: 0, max: 200, step: 5,
              value: (st.floor && st.floor > 0) ? st.floor : '',
              placeholder: 'No min',
              style: { width: '100%', padding: '5px 7px' },
              onchange: () => {
                const raw = String(flrInp.value || '').trim();
                if (!raw) { st.floor = 0; }
                else {
                  st.floor = clamp(parseInt(raw, 10) || 0, 0, 200);
                  if (st.ceiling > 0 && st.ceiling < 9999 && st.ceiling < st.floor) st.ceiling = st.floor;
                }
                persist(); drawCurve();
              },
            });
            const ceilInp = h('input', {
              type: 'number', min: 40, max: 999, step: 5,
              value: (st.ceiling > 0 && st.ceiling < 9999) ? st.ceiling : '',
              placeholder: 'Unlimited',
              style: { width: '100%', padding: '5px 7px' },
              onchange: () => {
                const raw = String(ceilInp.value || '').trim();
                if (!raw) { st.ceiling = 9999; }
                else {
                  const n = parseInt(raw, 10);
                  st.ceiling = (!n || n <= 0 || n >= 9999) ? 9999 : clamp(n, Math.max(40, st.floor || 0), 999);
                }
                persist(); drawCurve();
              },
            });
            const delBtn = stages.length > 2
              ? h('button', { type: 'button', class: 'btn', style: { padding: '4px 0', width: '32px', textAlign: 'center' }, title: 'Remove stage', text: '×', onclick: () => { stages.splice(idx, 1); persist(); drawCurve(); } })
              : h('span');
            return h('div', { style: rowGrid }, lvCell, flrInp, ceilInp, delBtn);
          });
          const addBtn = h('button', {
            type: 'button', class: 'btn', text: '+ Add stage',
            disabled: stages.length >= 8,
            style: { marginLeft: 'auto', padding: '5px 10px', fontSize: '12.5px' },
            onclick: () => {
              if (stages.length >= 8) return;
              const last = stages[stages.length - 1] || { level: 50, floor: 60, ceiling: 150 };
              const prev = stages[stages.length - 2] || { level: 25, floor: 40, ceiling: 90 };
              const midLv = Math.min(100, Math.max(prev.level + 1, Math.round((prev.level + last.level) / 2)));
              const cA = prev.ceiling >= 9999 ? 150 : prev.ceiling;
              const cB = last.ceiling >= 9999 ? 150 : last.ceiling;
              stages.push({ level: midLv === last.level ? Math.min(100, last.level + 5) : midLv, floor: Math.round(((prev.floor || 0) + (last.floor || 0)) / 2), ceiling: (prev.ceiling >= 9999 && last.ceiling >= 9999) ? 9999 : Math.round((cA + cB) / 2) });
              stages.sort((a, b) => a.level - b.level);
              persist(); drawCurve();
            },
          });
          customEl = h('div', {
            class: 'stack',
            style: { gap: '8px', padding: '10px 12px', border: '1px solid var(--border)', borderRadius: '10px', background: 'var(--bg-soft, rgba(255,255,255,0.02))' }
          },
            h('div', { class: 'row wrap', style: { gap: '6px', alignItems: 'center' } },
              h('span', { class: 'muted', style: { fontSize: '12.5px' }, text: 'Start from preset:' }),
              h('button', { type: 'button', class: 'chip', text: 'Gentle', onclick: () => loadPreset('gentle') }),
              h('button', { type: 'button', class: 'chip', text: 'Balanced', onclick: () => loadPreset('balanced') }),
              h('button', { type: 'button', class: 'chip', text: 'Challenging', onclick: () => loadPreset('challenging') }),
              addBtn),
            hdr,
            ...rows,
            h('div', { class: 'muted', style: { fontSize: '12px' }, text: 'Leave Min BP or Max BP blank for unlimited.' }));
        }
        let tierSection = null;
        if (cm !== 'off') {
          const cells = CURVE_TIERS.map(([k, lbl, tip]) => {
            const checked = S.yao[k] !== false;
            const inp = h('input', { type: 'checkbox', 'aria-label': 'Power curve for ' + lbl + ' trainers' });
            inp.checked = checked;
            inp.addEventListener('change', () => { S.yao[k] = inp.checked; persist(); drawCurve(); });
            return h('div', { class: 'tier-cell' + (checked ? ' on' : '') },
              h('div', { class: 'name' }, h('span', { class: 't', text: lbl }), infoButton(tip, 'options/difficulty.html')),
              h('label', { class: 'switch' }, inp, h('span', { class: 'track' }), h('span', { class: 'thumb' })));
          });
          const onFor = CURVE_TIERS.filter(([k]) => S.yao[k] !== false).map(([, lbl]) => lbl);
          tierSection = h('div', { class: 'stack', style: { gap: '8px' } },
            h('div', { class: 'subblock-divider' }),
            h('div', { class: 'subblock-label', text: 'Apply power curve to' }),
            h('div', { class: 'tier-row' }, ...cells),
            h('div', { class: 'now' + (onFor.length ? ' on' : ''), text: onFor.length ? 'On for: ' + onFor.join(', ') + ' trainers.' : 'Off: no trainer tier is capped.' }));
        }
        curveBox.replaceChildren(
          segControl(CURVE_MODES, cm, (v) => {
            S.yao.movesetCurveMode = v;
            S.yao.incrementalMovesets = (v !== 'off');
            persist();
            updateSideCounts();
            drawCurve();
          }, false),
          h('div', { class: 'muted', style: { fontSize: '12.5px' }, text: cm === 'off' ? 'Off: no power ceiling or floor curve; trainers pick freely from any move they can learn.' : 'Smoothly interpolates floor and ceiling across every single level:' }),
          milestonePills,
          customEl,
          tierSection);
      };
      drawCurve();
      el.append(curveBox);
    }
    if (block.tiers) {
      const fields = block.tiers.map(fieldByKey);
      const cells = fields.map((f, i) => {
        if (!f) return null;
        const checked = !!S.values[f.key];
        const input = h('input', { type: 'checkbox', 'aria-label': block.title + ' for ' + tierNames[i] + ' trainers' });
        input.checked = checked;
        input.addEventListener('change', () => setVal(f.key, input.checked, rerender));
        return h('div', { class: 'tier-cell' + (checked ? ' on' : '') }, h('div', { class: 'name' }, h('span', { class: 't', text: tierNames[i] }), infoButton(f.tooltip, wikiForKey(f.key))), h('label', { class: 'switch' }, input, h('span', { class: 'track' }), h('span', { class: 'thumb' })));
      });
      el.append(h('div', { class: 'tier-row' }, ...cells));
      const onFor = fields.map((f, i) => (f && S.values[f.key] ? tierNames[i] : null)).filter(Boolean);
      el.append(h('div', { class: 'now' + (onFor.length ? ' on' : ''), text: onFor.length ? 'On for: ' + onFor.join(', ') + ' trainers.' : 'Off: nobody is changed.' }));
      if (block.extras) {
        const anyOn = fields.some((f) => f && S.values[f.key]);
        if (block.extrasTitle) el.append(h('div', { class: 'subblock-divider' }), h('div', { class: 'subblock-label', text: block.extrasTitle }));
        const extras = block.extras.map(([k, text]) => {
          const f = fieldByKey(k); if (!f) return null;
          const input = h('input', { type: 'checkbox', 'aria-label': f.label || k, disabled: !anyOn });
          input.checked = !!S.values[k];
          input.addEventListener('change', () => setVal(k, input.checked, rerender));
          return h('div', { class: 'opt' + (anyOn ? '' : ' dep-off') }, h('div', { class: 'name' }, h('span', { class: 't', text: f.label || k }), infoButton(text)), h('label', { class: 'switch' }, input, h('span', { class: 'track' }), h('span', { class: 'thumb' })));
        });
        el.append(h('div', { class: 'stack', style: { gap: '2px' } }, ...extras));
      }
    }
    if (block.yaoToggles) {
      if (block.yaoTogglesTitle) el.append(h('div', { class: 'subblock-divider' }), h('div', { class: 'subblock-label', text: block.yaoTogglesTitle }));
      const START_KEYS = {
        movesetsMatchStats: ['movesetsMatchStatsStartLevel', 'applies to all non-mixed attackers by Lv '],
        movesetsDropWeakLate: ['movesetsDropWeakStartLevel', 'reaches 100% of the stage power floor by Lv '],
      };
      for (const [key, label, tip] of block.yaoToggles) {
        const wrap = h('div', { class: 'stack', style: { gap: '4px' } });
        const drawToggle = () => {
          const on = S.yao[key] !== false;
          const i = h('input', { type: 'checkbox', 'aria-label': label }); i.checked = on;
          i.addEventListener('change', () => { S.yao[key] = i.checked; persist(); updateSideCounts(); drawToggle(); });
          let startRow = null;
          if (on && START_KEYS[key]) {
            const [sKey, rampDesc] = START_KEYS[key];
            const stored = parseInt(S.yao[sKey] ?? 0, 10) || 0;
            const shownLv = stored > 0 ? clamp(stored, 1, 100) : scaleLevelGlobal(26);
            const inp = h('input', {
              type: 'number', min: 1, max: 100, value: shownLv,
              style: { width: '68px', padding: '4px 8px', borderRadius: '8px', border: '1px solid var(--border)', background: 'var(--bg-2, #121526)', color: 'var(--text)', fontFamily: 'var(--mono)' },
            });
            const hint = h('span', { class: 'faint', style: { fontSize: '12px' }, 'data-no-i18n': true });
            const updHint = (lv) => {
              const fullLv = Math.min(100, lv + 20);
              hint.textContent = gymContextLabel(lv) + ' · ' + rampDesc + fullLv;
            };
            updHint(shownLv);
            inp.addEventListener('change', () => {
              const val = clamp(parseInt(inp.value, 10) || shownLv, 1, 100);
              inp.value = val;
              S.yao[sKey] = val;
              updHint(val);
              persist();
            });
            startRow = h('div', { class: 'row wrap', style: { gap: '8px', alignItems: 'center', paddingLeft: '12px', paddingBottom: '4px' } },
              h('span', { class: 'muted', style: { fontSize: '12.5px' }, text: 'Starts scaling at Lv' }), inp, hint);
          }
          wrap.replaceChildren(
            h('div', { class: 'opt' }, h('div', { class: 'name' }, h('span', { class: 't', text: label }), infoButton(tip, 'options/difficulty.html')), h('label', { class: 'switch' }, i, h('span', { class: 'track' }), h('span', { class: 'thumb' }))),
            startRow);
        };
        drawToggle();
        el.append(wrap);
      }
    }
    if (!block.tiers && !block.movesetCurve && !block.yaoToggles) {
      const parts = (block.keys || []).map(fieldByKey).filter(Boolean).map((f) => renderField(f, '', rerender));
      el.append(h('div', { class: 'stack', style: { gap: '2px' } }, ...parts));
    }
    body.append(el);
  }
  return body;
}

// Added (13/10/2026, web UI feedback item 50): the wild Pokemon group was a flat list of eighteen options whose names
// ("1 Per Encounter Set", "Keep Set/Zone Themes", "Similar Strength"...) read as near duplicates. This presents the
// same native settings as plain choices: ONE "how are Pokemon replaced" picker (mapped onto randomizeWildPokemon plus
// wildPokemonZoneMod, so saved settings and settings strings are untouched and old files load exactly as before),
// then separate, titled blocks for "which Pokemon may appear", "collecting rules", catch rate, held items and levels.
const WILD_MODES = [
  { id: 'ORIGINAL', title: 'Original', short: 'Wild Pokemon stay as in the game.',
    long: 'Nothing about who lives where is changed. You can still change their levels, catch rate or held items below.',
    example: 'Route 1 still has Pidgey and Rattata.' },
  { id: 'NONE', title: 'Completely random', short: 'Every slot of every area gets its own random Pokemon.',
    long: 'The most chaotic choice. Each slot is rolled on its own, so two slots that held the same Pokemon in the game can become two unrelated ones, even on the same route. Each area ends up with a handful of different Pokemon. In Omega Ruby and Alpha Sapphire this is approximated per map, because the exact version crashes the DexNav.',
    example: 'The two Pidgey slots of Route 1 become Gengar and Magikarp.' },
  { id: 'SWAP', title: 'Swap each Pokemon for another', short: 'Every Pokemon is replaced by one other Pokemon and always the same one. Choose how wide that swap applies.',
    long: 'Each original Pokemon is exchanged for ONE new Pokemon, wherever the swap applies, so the places stay recognizable: if Pidgey becomes Growlithe, every Pidgey slot there becomes Growlithe. The only choice is how far that swap reaches.',
    example: 'Pidgey becomes Growlithe in every slot the swap covers.' },
];
// How far a swap reaches. Each value is a wildPokemonZoneMod value, from the narrowest area to the widest.
const WILD_SCOPES = [
  { id: 'ENCOUNTER_SET', title: 'Each encounter set', long: 'A set is one list of Pokemon (the grass of a route, its surfing water, one cave floor). The swap is decided separately for each set, so the grass and the water of the same route are unrelated.',
    example: 'Route 1 grass: Pidgey becomes Growlithe. Route 1 surfing: its own, different swap.' },
  { id: 'MAP', title: 'Each map', long: 'A map is a route, or one floor of a cave or tower. The swap is the same for every set on that map (grass, surfing, fishing), and different maps are decided separately.',
    example: 'On Route 1, Pidgey is Growlithe in the grass and when fishing. On Route 2, Pidgey is something else.' },
  { id: 'NAMED_LOCATION', title: 'Each named place', long: 'Maps with the same place name share one swap, so all floors of a cave or all parts of a forest agree.',
    example: 'Every floor of Mt. Moon turns Zubat into the same Pokemon.' },
  { id: 'GAME', title: 'The whole game', long: 'One swap for the entire game, the classic species swap of the original randomizer. Easy to learn: you only have to remember one table.',
    example: 'Pidgey is Growlithe on every route, in every cave, on every shore.' },
];
const WILD_MODE_KEYS = ['wildPokemonZoneMod', 'randomizeWildPokemon'];

function wildModeOf() {
  if (!S.values.randomizeWildPokemon) return 'ORIGINAL';
  const z = S.values.wildPokemonZoneMod || 'GAME';
  return z === 'NONE' ? 'NONE' : 'SWAP';
}

function renderWildBlocks(g, rerender) {
  const fieldByKey = (k) => g.fields.find((f) => f.key === k && !isHiddenField(f.key));
  const zoneField = g.fields.find((f) => f.key === 'wildPokemonZoneMod');
  const zoneValues = zoneField ? zoneField.options.map((o) => o.value) : [];
  const scopes = WILD_SCOPES.filter((m) => zoneValues.includes(m.id));
  const modes = WILD_MODES.filter((m) => m.id === 'ORIGINAL' || (m.id === 'NONE' ? zoneValues.includes('NONE') : scopes.length > 0));
  const mode = wildModeOf();
  const body = h('div', { class: 'stack', style: { gap: '18px' } });

  // 1. the mode picker. It is also the on/off switch of wild randomization (the group's own switch is hidden).
  const picker = h('div', { class: 'stack', style: { gap: '8px' }, role: 'radiogroup', 'aria-label': 'How wild Pokemon are replaced' });
  modes.forEach((m) => {
    const sel = m.id === mode;
    const card = h('button', { type: 'button', role: 'radio', 'aria-checked': String(sel), class: 'mode-card' + (sel ? ' on' : ''), onclick: () => {
      if (m.id === 'ORIGINAL') { S.values.randomizeWildPokemon = false; }
      else if (m.id === 'NONE') { S.values.randomizeWildPokemon = true; S.values.wildPokemonZoneMod = 'NONE'; }
      else { S.values.randomizeWildPokemon = true; S.values.wildPokemonZoneMod = (S.wildScope && scopes.some((x) => x.id === S.wildScope)) ? S.wildScope : scopes[scopes.length - 1].id; }
      persist(); rerender(); updateSideCounts();
    } },
      h('span', { class: 'mode-title', text: m.title }),
      h('span', { class: 'mode-short', text: m.short }),
      sel ? h('span', { class: 'mode-long', text: m.long }) : null,
      sel && m.id !== 'SWAP' ? h('span', { class: 'mode-example', text: 'Example: ' + m.example }) : null);
    picker.append(card);
  });
  const scopeBox = (() => {
    if (mode !== 'SWAP') return null;
    const cur = scopes.find((x) => x.id === S.values.wildPokemonZoneMod) || scopes[scopes.length - 1];
    return h('div', { class: 'stack', style: { gap: '8px' } },
      h('label', { class: 'field', text: 'How far does a swap reach?' }),
      h('div', { class: 'row wrap' }, ...scopes.map((x) => h('button', { class: 'chip' + (x.id === cur.id ? ' on' : ''), type: 'button', text: x.title, onclick: () => { S.wildScope = x.id; S.values.wildPokemonZoneMod = x.id; persist(); rerender(); updateSideCounts(); } }))),
      h('div', { class: 'muted', style: { fontSize: '14px' }, text: cur.long }),
      h('div', { class: 'mode-example' }, h('span', { text: 'Example:' }), ' ', h('span', { text: cur.example })));
  })();
  body.append(h('div', { class: 'subblock stack', style: { gap: '10px' } },
    h('div', null, h('h4', { text: 'How are wild Pokemon replaced?' }), h('div', { class: 'faint', style: { fontSize: '13px' }, text: 'Pick one. This is also the on/off switch: with Original, wild Pokemon are not randomized and only the options at the bottom apply.' })),
    picker, scopeBox));

  const add = (el) => { if (el) body.append(el); };
  const randomized = mode !== 'ORIGINAL';
  const sharesAreas = mode === 'SWAP' && ['MAP', 'NAMED_LOCATION', 'GAME'].includes(S.values.wildPokemonZoneMod);
  const fieldRows = (keys, extraOff) => keys.map(fieldByKey).filter(Boolean).map((f) => {
    const row = renderField(f, '', rerender);
    if (extraOff && extraOff(f)) { row.classList.add('dep-off'); row.querySelectorAll('input,select,button').forEach((c) => { c.disabled = true; }); }
    return row;
  });
  const block = (title, desc, rows, note) => !randomized ? null : h('div', { class: 'subblock stack', style: { gap: '10px' } },
    h('div', null, h('h4', { text: title }), h('div', { class: 'faint', style: { fontSize: '13px' }, text: desc })),
    h('div', { class: 'stack', style: { gap: '2px' } }, ...rows),
    note ? h('div', { class: 'now' + (note.on ? ' on' : '') }, note.parts || note.text) : null);

  // 2. split by encounter type + time of day (only meaningful with a shared area)
  const split = fieldByKey('splitWildZoneByEncounterTypes');
  if (split || fieldByKey('useTimeBasedEncounters')) {
    const splitOn = !!S.values.splitWildZoneByEncounterTypes;
    add(block('Areas', 'What counts as the same place when a species is swapped.',
      [...fieldRows(['splitWildZoneByEncounterTypes'], () => !sharesAreas), ...fieldRows(['useTimeBasedEncounters'])],
      { on: randomized && sharesAreas && splitOn, text: !sharesAreas && randomized ? '"Split by encounter types" only has an effect when a species is replaced the same way across a map, place or the whole game.' : (splitOn ? 'A Tentacool you surf into and a Tentacool you fish up are replaced by different Pokemon.' : 'Walking, surfing and fishing share the same swap.') }));
  }

  // 3. which Pokemon may appear
  const strength = !!S.values.similarStrengthEncounters;
  const typeMod = S.values.wildPokemonTypeMod;
  const evoMod = S.values.wildPokemonEvolutionMod;
  const filterBits = [];
  if (strength) filterBits.push('about as strong as the original');
  if (typeMod === 'RANDOM_THEMES') filterBits.push('one random type per area'); else if (typeMod === 'KEEP_PRIMARY') filterBits.push('same primary type as the original');
  if (S.values.keepWildTypeThemes) filterBits.push('areas that had a type theme keep it');
  if (evoMod === 'BASIC_ONLY') filterBits.push('only Pokemon that do not evolve from another'); else if (evoMod === 'KEEP_STAGE') filterBits.push('same evolution stage as the original');
  if (S.values.keepWildEvolutionFamilies) filterBits.push('evolution families stay together');
  if (S.values.blockWildLegendaries) filterBits.push('no legendaries');
  add(block('Which Pokemon may appear', 'Rules that narrow down the new Pokemon. Each one only filters; none of them changes where Pokemon live. They stack: a replacement has to satisfy all that are on, and if nothing fits the rules the closest choice is used.',
    fieldRows(['similarStrengthEncounters', 'wildPokemonTypeMod', 'keepWildTypeThemes', 'wildPokemonEvolutionMod', 'keepWildEvolutionFamilies', 'blockWildLegendaries', 'allowWildAltFormes']),
    { on: filterBits.length > 0, parts: filterBits.length ? [h('span', { text: 'Replacements are:' }), ' ', ...filterBits.flatMap((bit, i) => [i ? '; ' : '', h('span', { text: bit })]), '.'] : 'No filter: any Pokemon of the game can appear anywhere.' }));

  // 4. collecting
  add(block('Collecting', 'Rules about being able to complete the Pokedex and about low-level routes.',
    fieldRows(['catchEmAllEncounters', 'balanceShakingGrass']),
    { on: !!S.values.catchEmAllEncounters, text: S.values.catchEmAllEncounters ? 'Every Pokemon is placed somewhere before any is placed twice (as far as the other rules allow).' : 'The same Pokemon may appear in many places while others appear nowhere.' }));

  // 5. these work with or without randomizing
  const always = (title, desc, keys) => h('div', { class: 'subblock stack', style: { gap: '10px' } },
    h('div', null, h('h4', { text: title }), h('div', { class: 'faint', style: { fontSize: '13px' }, text: desc })),
    h('div', { class: 'stack', style: { gap: '2px' } }, ...fieldRows(keys)));
  body.append(always('Catch rate', 'Make Pokemon easier to catch. Works with or without randomizing them.', ['useMinimumCatchRate', 'minimumCatchRateLevel']));
  body.append(always('Held items', 'The items wild Pokemon carry.', ['randomizeWildPokemonHeldItems', 'banBadRandomWildPokemonHeldItems']));
  body.append(always('Levels', 'Raise or lower the level of every wild Pokemon by a percentage. Works with or without randomizing them.', ['wildLevelsModified', 'wildLevelModifier']));
  return body;
}

function renderGroup(g, q) {
  const card = h('div', { class: 'card group' });
  if (isHiddenGroup(g.id)) { card.classList.add('hidden'); return card; }
  const draw = () => {
    card.replaceChildren();
    const on = groupOn(g);
    const visibleFields = g.fields.filter((f) => !isHiddenField(f.key)).filter((f) => !q || matches(f, q) || (f.type === 'miscTweaks' && f.tweaks.some((t) => ((t.label || '') + (t.tooltip || '')).toLowerCase().includes(q))));
    const mainMatches = g.main && matches(g.main, q);
    if (q && !visibleFields.length && !mainMatches && !((g.title || '').toLowerCase().includes(q))) { card.classList.add('hidden'); return; }
    card.classList.remove('hidden');
    let mainHelp = null;
    const head = h('div', { class: 'group-head' }, h('div', { class: 'row' }, h('h3', null, hl(g.title, q)), g.main && (g.main.tooltip || wikiForKey(g.main.key)) ? infoButton(g.main.tooltip, wikiForKey(g.main.key)) : null));
    if (g.main) {
      if (g.main.type === 'bool') {
        const input = h('input', { type: 'checkbox', 'aria-label': g.title }); input.checked = !!S.values[g.main.key];
        input.addEventListener('change', () => { setVal(g.main.key, input.checked, draw); });
        // The wild Pokemon group has no switch of its own: its mode picker (Original / random / swap) is the on/off.
        if (g.id !== 'wild') head.append(h('label', { class: 'switch' }, input, h('span', { class: 'track' }), h('span', { class: 'thumb' })));
      } else {
        const opts = g.main.options;
        if (opts.length <= 5) head.append(segControl(opts, S.values[g.main.key], (v) => setVal(g.main.key, v, draw)));
        else {
          const sel = h('select', { style: { maxWidth: '360px' }, 'aria-label': g.title }, opts.map((o) => h('option', { value: o.value, text: o.label })));
          sel.value = S.values[g.main.key]; sel.addEventListener('change', () => setVal(g.main.key, sel.value, draw));
          head.append(sel);
          mainHelp = optionHelp(opts, S.values[g.main.key]);
        }
      }
    }
    card.append(head);
    if (mainHelp) card.append(mainHelp);
    if (visibleFields.length) {
      const body = h('div', { class: 'group-body' + ((on || q || g.id === 'wild') ? '' : ' collapsed') });
      if (!q && g.id === 'wild' && g.fields.some((f) => f.key === 'wildPokemonZoneMod')) body.append(renderWildBlocks(g, draw));
      else if (!q && SUBGROUPS[g.id]) body.append(renderSubgroups(g, draw));
      else visibleFields.forEach((f) => body.append(renderField(f, q, draw)));
      card.append(body);
      if (!on && !q && g.id !== 'wild') card.append(h('div', { class: 'faint', style: { marginTop: '8px', fontSize: '13px' }, text: g.main && g.main.type === 'bool' ? 'Turn this on to see its options.' : 'Choose something other than "' + g.main.options[0].label + '" to see its options.' }));
    }
  };
  draw();
  return card;
}

// Fixed (11/10/2026, style polish item 3): toggles .show (visibility) instead of .hidden (display:none), so
// the count badge's fixed-width slot always stays in the sidebar button's flex layout, present or not. See
// .side .count in app.css.
function updateSideCounts() {
  if (!S.schema) return;
  $$('.side button[data-sec]').forEach((b) => {
    const n = changedCount(b.dataset.sec);
    const c = $('.count', b);
    if (c) { c.textContent = n || ''; c.classList.toggle('show', !!n); }
  });
}

function renderRandomizer() {
  const root = $('#view-rand');
  root.replaceChildren();
  const q = S.search.trim().toLowerCase();
  const sections = S.schema.sections;
  const side = h('div', { class: 'side' }, ...sections.map((s) => h('button', { type: 'button', 'data-sec': s.id, class: s.id === S.section && !q ? 'active' : '', onclick: () => { S.section = s.id; S.search = ''; renderRandomizer(); } }, h('span', { class: 't', text: s.title }), h('span', { class: 'count' }))));
  const searchInput = h('input', { type: 'search', placeholder: 'Search every option…', value: S.search, 'aria-label': 'Search options' });
  searchInput.addEventListener('input', () => { S.search = searchInput.value; const pos = searchInput.selectionStart; renderRandomizerContent(); });
  const content = h('div', { id: 'rand-content' });
  const presets = h('div', { class: 'row wrap' }, ...Object.entries(PRESETS).map(([k, p]) => {
    const b = h('button', { class: 'chip', type: 'button', text: p.label, onclick: () => applyPreset(k) });
    b.addEventListener('mouseenter', () => showTip(b, p.hint)); b.addEventListener('mouseleave', hideTip);
    return b;
  }), h('span', { style: { flex: 1 } }),
    h('button', { class: 'btn small', type: 'button', onclick: openSettingsIO, text: 'Import / export settings' }));
  root.append(
    h('div', { class: 'row spread wrap', style: { marginBottom: '16px' } }, h('div', null, h('h2', { text: 'The randomizer' }), h('div', { class: 'muted', text: 'Everything here is the original randomizer. Options that are off are hidden until you turn their topic on.' }))),
    h('div', { class: 'card', style: { marginBottom: '16px' } }, h('div', { class: 'stack' }, h('div', { class: 'search' }, h('span', { html: ICON.search }), searchInput), presets)),
    h('div', { class: 'rand-layout' }, side, content),
    h('div', { class: 'row', style: { justifyContent: 'flex-end', marginTop: '26px' } }, h('button', { class: 'btn primary', onclick: () => go('run'), text: 'Continue to the run →' })),
  );
  renderRandomizerContent();
  updateSideCounts();
}

// Which native section each of this program's own features (built by buildYaoCards(), below) belongs in.
// Added (11/10/2026, web UI feedback item 17): these used to all live together on a separate "Extras" step,
// which the project owner asked to stop doing ("I am not trying to add extras, I am trying to do a better
// more complete randomizer"). Placement reasoning, matching upstream's own section split (see
// settings-meta.json): the per-species stat editor and the whole-dex stat booster both edit base stats, so
// they join "pokemon" (which already has a native "Base Statistics"/"Base Stat Totals" group); the custom
// evolution editor joins "pokemon" too, right alongside the native "evolutions" group it extends. Shiny
// chance and egg boxes both concern wild/static/gift Pokemon, so they join "wild" (shiny also quietly covers
// trainer Pokemon; its own card explains that, since trainers do not otherwise get a shiny control of their
// own). Shop items join "items" next to the native shop settings. Mega finale is specifically about trainer
// battles, so it joins "trainers". Locke and Soft-locke touch both items and Pokemon Centers and fit no
// single upstream panel, so they get their own "gamemodes" section (added in loadRom()). Player sprites stay
// out of every section on purpose (hidden from the web UI for this release, see buildYaoCards()).
function yaoCardsForSection(id, cards) {
  switch (id) {
    case 'general': return [cards.prematureEvosCard, cards.levelCard];
    case 'pokemon': return [cards.boostCard, cards.statEditCard, cards.excludedAbilitiesCard, cards.evoCard, cards.fullEvoCard, cards.stoneCard, cards.evoScaleCard];
    case 'moves': return [cards.moveEditCard, cards.movePpCard, cards.excludedMovesCard];
    case 'wild': return [cards.staticAndTradeCard, cards.eggCard, cards.shinyCard];
    case 'items': return [cards.shopCard, cards.npcGiftsCard, cards.tmScopeCard, cards.abilityCapsuleCard];
    case 'difficulty': return [cards.difficultyPresetCard, cards.incrementalDifficultyCard, cards.gauntletCard, cards.itemsCard, cards.battleRulesCard, cards.megaCard, cards.earlyPlayerMegaCard, cards.hardLevelCapsCard];
    case 'gamemodes': return [cards.lockeCard];
    default: return [];
  }
}

// Added (11/10/2026, settings grouping pass): interleaves the Pokemon panel's native groups with this
// program's own base-stat and evolution features, instead of rendering every native group first and every YAO
// card afterwards at the bottom of the section. Two families are built:
//  - "Base Stats": the native "Base stats" and "Base stat total" groups (settings-meta.json ids "basestats"
//    and "bst"), the YAO stat booster, and the YAO per-species stat editor, all under one shared heading, in
//    the order they actually run in GameRandomizer (whole-dex base stats, then the whole-dex booster, then the
//    per-species editor, which is always the final word). "Updates and EXP curves" (id "basestatsupdate") is
//    left out of the family on purpose: it mixes base-stat updating with EXP curve settings that have nothing
//    to do with base stats, so folding it in would group unrelated things together.
//  - The custom evolution editor renders immediately after the native "Evolutions" group, instead of at the
//    very end of the section past "Evolution fixes" and "Colors", since it directly extends that group.
// Every other native group (types, abilities, evolution fixes, colors) renders in its original schema order.
function renderPokemonSection(content, sec, byId, yaoCards) {
  let shown = 0;
  const visible = (c) => c && !c.classList.contains('hidden');
  const append = (c) => { if (visible(c)) { content.append(c); shown++; } };
  let skipBst = false;
  for (const g of sec.groups) {
    if (skipBst && g.id === 'bst') { skipBst = false; continue; }
    if (g.id === 'basestats') {
      const pieces = [byId.basestats, byId.bst, yaoCards.boostCard, yaoCards.statEditCard].filter(visible);
      if (pieces.length) { content.append(h('div', { class: 'family' }, h('h3', { class: 'family-title', text: 'Base Stats' }), ...pieces)); shown += pieces.length; }
      skipBst = true;
      continue;
    }
    // "Evolution timing" family added (11/10/2026, web UI feedback item 28): the native "Evolution fixes" group
    // (which holds "Make Evolutions Easier" and its level slider) and this program's own evolution level scale
    // both change WHEN Pokemon evolve, and the two silently stack (see the comment on evoScaleCard above), so
    // they are grouped under one heading the same way "Base Stats" groups base-stat controls above.
    if (g.id === 'evoeasier') {
      const pieces = [byId.evoeasier, yaoCards.fullEvoCard, yaoCards.stoneCard, yaoCards.evoScaleCard].filter(visible);
      if (pieces.length) { content.append(h('div', { class: 'family' }, h('h3', { class: 'family-title', text: 'Evolution timing' }), ...pieces)); shown += pieces.length; }
      continue;
    }
    append(byId[g.id]);
    if (g.id === 'abilities') append(yaoCards.excludedAbilitiesCard);
    if (g.id === 'evolutions') append(yaoCards.evoCard);
  }
  return shown;
}

// Added (11/10/2026, settings grouping pass, lighter check over the other panels): a smaller, generic version
// of the interleaving above for the pairs that turned out to be genuinely tight (one YAO card about exactly
// what one native group covers), without the "Base Stats" family's shared wrapper, which is only worth the
// extra visual weight where several controls (two native groups plus two YAO cards) are involved.
function renderSectionWithAttachments(content, sec, byId, attachAfter, trailing) {
  let shown = 0;
  const append = (c) => { if (c && !c.classList.contains('hidden')) { content.append(c); shown++; } };
  for (const g of sec.groups) {
    append(byId[g.id]);
    (attachAfter[g.id] || []).forEach(append);
  }
  (trailing || []).forEach(append);
  return shown;
}

function renderRandomizerContent() {
  const content = $('#rand-content');
  if (!content) return;
  const q = S.search.trim().toLowerCase();
  content.replaceChildren();
  let shown = 0;
  // This program's own features are rebuilt fresh on every render, same as the native groups just below, so
  // they always reflect the current game and values. They are left out of a text search: they are controls,
  // not searchable option text, and search already narrows down to a single flat list across every section.
  const yaoCards = (!q && S.rom) ? buildYaoCards() : null;
  for (const sec of S.schema.sections) {
    if (!q && sec.id !== S.section) continue;
    const byId = {};
    const cards = sec.groups.map((g) => { const c = renderGroup(g, q); byId[g.id] = c; return c; }).filter((c) => !c.classList.contains('hidden'));
    const extra = yaoCards ? yaoCardsForSection(sec.id, yaoCards).filter(Boolean) : [];
    if (!cards.length && !extra.length) continue;
    if (q) content.append(h('h3', { class: 'faint', style: { margin: '18px 4px 8px', letterSpacing: '.1em', textTransform: 'uppercase', fontSize: '12px' }, text: sec.title }));
    // Grouping pass (11/10/2026): in the Pokemon panel, native and YAO controls that change the same kind of
    // thing used to render far apart (every native group card first, then every YAO card at the very bottom
    // of the section), which read as messy even after the earlier "fold into native sections" work. See
    // renderPokemonSection() below for the interleaved layout; every other section keeps the simple
    // native-cards-then-extras order, since nothing else in this interface has as many related pairs.
    // Lighter pass over the other panels (11/10/2026, settings grouping pass): the egg box is specifically
    // about static/gift Pokemon, so it renders right after the native "Static Pokemon and gifts" group rather
    // than at the very bottom of the Wild panel, past "Totem..." and "In game trades". Shops, custom items
    // likewise render right after the native "Shops" group rather than after every Items group. Real shiny
    // chance is left where it was (the Wild panel's end): it covers wild, static, gift, egg AND trainer
    // Pokemon at once, so it does not belong to any single native group any more than another. Mega finale
    // (Trainers) and Locke (its own Game Modes section) were checked the same way and found to already sit
    // reasonably (neither is about one specific native Trainers group), so they are unchanged.
    if (!q && sec.id === 'pokemon' && yaoCards) {
      shown += renderPokemonSection(content, sec, byId, yaoCards);
    } else if (!q && sec.id === 'wild' && yaoCards) {
      shown += renderSectionWithAttachments(content, sec, byId, { static: [yaoCards.staticAndTradeCard, yaoCards.eggCard] }, [yaoCards.shinyCard]);
    } else if (!q && sec.id === 'moves' && yaoCards) {
      shown += renderSectionWithAttachments(content, sec, byId, { movedata: [yaoCards.moveEditCard, yaoCards.movePpCard, yaoCards.excludedMovesCard] }, []);
    } else if (!q && sec.id === 'items' && yaoCards) {
      shown += renderSectionWithAttachments(content, sec, byId, { shops: [yaoCards.shopCard] }, [yaoCards.npcGiftsCard, yaoCards.tmScopeCard, yaoCards.abilityCapsuleCard]);
    } else if (!q && sec.id === 'difficulty' && yaoCards) {
      if (yaoCards.difficultyPresetCard) { content.append(yaoCards.difficultyPresetCard); shown++; }
      if (yaoCards.incrementalDifficultyCard) { content.append(yaoCards.incrementalDifficultyCard); shown++; }
      shown += renderSectionWithAttachments(content, sec, byId, { trainerlevels: [yaoCards.gauntletCard], trainermoves: [yaoCards.itemsCard] }, [yaoCards.battleRulesCard, yaoCards.megaCard, yaoCards.earlyPlayerMegaCard, yaoCards.hardLevelCapsCard]);
    } else {
      cards.forEach((c) => content.append(c));
      extra.forEach((c) => content.append(c));
      shown += cards.length + extra.length;
    }
  }
  if (!shown) content.append(h('div', { class: 'card muted', text: 'No option matches "' + S.search + '".' }));
  $$('.side button[data-sec]').forEach((b) => b.classList.toggle('active', !q && b.dataset.sec === S.section));
}

// Reworked (28/11/2026): .rnqs replaced in the web UI by complete .json and .yaml preset files that
// preserve every native and YAO setting without leaving anything behind.
function openSettingsIO() {
  const area = h('textarea', { rows: 4, placeholder: 'Paste a .json or .yaml preset (or settings string) here', style: { fontFamily: 'var(--mono)', fontSize: '12.5px' } });
  const fileInput = h('input', { type: 'file', accept: '.json,.yaml,.yml,application/json,text/yaml,application/x-yaml,text/plain', class: 'sr', id: 'preset-file' });
  fileInput.addEventListener('change', async () => {
    const f = fileInput.files[0]; if (!f) return;
    const buf = new Uint8Array(await f.arrayBuffer());
    let bin = ''; buf.forEach((b) => { bin += String.fromCharCode(b); });
    if (await importSettings({ file: btoa(bin) })) handle.close();
  });
  const downloadFile = async (format = 'json') => {
    try {
      const isYaml = format === 'yaml';
      const r = await api(isYaml ? '/api/settings/export-yaml' : '/api/settings/export-readable', { values: S.values, yao: cleanYao() });
      const bytes = new TextEncoder().encode(r.text);
      const url = URL.createObjectURL(new Blob([bytes], { type: isYaml ? 'text/yaml' : 'application/json' }));
      const name = (S.rom && S.rom.name ? S.rom.name.replace(/[^A-Za-z0-9._ -]+/g, '').trim().replace(/ +/g, '-') : 'settings') + (isYaml ? '.yao.yaml' : '.yao.json');
      const a = h('a', { href: url, download: name }); document.body.append(a); a.click(); a.remove();
      setTimeout(() => URL.revokeObjectURL(url), 4000);
      toast('Settings saved as ' + name + ' (check your downloads folder).', 'ok', 7000);
    } catch (e) { toast(e.message, 'bad'); }
  };
  const handle = openModal({
    title: 'Import or export settings',
    body: h('div', { class: 'stack' },
      h('div', { class: 'card stack', style: { background: 'transparent' } },
        h('h3', { text: 'Export: save your current settings' }),
        h('div', { class: 'muted', style: { fontSize: '14px' }, text: 'Saves every option in the randomizer, including all YAO extras (shiny, Locke, shops, evolutions, filters, gauntlets...), as a complete .json or .yaml file so nothing is left behind.' }),
        h('div', { class: 'row wrap' },
          h('button', { class: 'btn primary', type: 'button', text: 'Download preset (.json)', onclick: () => downloadFile('json') }),
          h('button', { class: 'btn', type: 'button', text: 'Download preset (.yaml)', onclick: () => downloadFile('yaml') }))),
      h('div', { class: 'card stack', style: { background: 'transparent' } },
        h('h3', { text: 'Import: load settings you saved before' }),
        h('div', { class: 'muted', style: { fontSize: '14px' }, text: 'Upload a .json or .yaml preset file, or paste its contents below. It replaces what is set now.' }),
        h('div', { class: 'row wrap' }, h('label', { class: 'btn', for: 'preset-file', text: 'Upload preset (.json or .yaml)' }), fileInput),
        area,
        h('div', null, h('button', { class: 'btn', type: 'button', text: 'Load pasted settings', onclick: async () => { if (area.value.trim()) { if (await importSettings({ text: area.value.trim() })) handle.close(); } else toast('Paste a preset first.', 'bad'); } })))),
  });
}

async function importSettings(payload) {
  try {
    const r = await api('/api/settings/import', payload);
    for (const [k, v] of Object.entries(r.values || {})) if (k in S.defaults) S.values[k] = v;
    S.yao = fromServerYao(r.yao);
    for (const warning of r.warnings || []) toast(warning, 'info', 10000);
    S.yao.eggBox = Object.assign(defaultYao().eggBox, S.yao.eggBox || {});
    S.yao.megaFinale = Object.assign(defaultYao().megaFinale, S.yao.megaFinale || {});
    if (!Array.isArray(S.yao.battleStyleRules)) S.yao.battleStyleRules = [];
    S.yao.evolutionScale = Object.assign(defaultYao().evolutionScale, S.yao.evolutionScale || {});
    if (r.seed) S.run.seed = String(r.seed);
    persist(); renderRandomizer();
    if (r.yao && r.yao.warnings && r.yao.warnings.length) toast(r.yao.warnings.join('\n'), 'info', 9000);
    toast(r.seed ? 'Settings and seed loaded.' : 'Settings loaded.', 'ok');
    return true;
  } catch (e) { toast(e.message, 'bad', 8000); return false; }
}

// ------------------------------------------------------------------ this program's own feature helpers
function reasonNotice(prefix, reason, suffix) {
  return h('div', { class: 'notice' }, h('span', { text: prefix }), ' ', h('span', { text: reason }),
    suffix ? ' ' : null, suffix ? h('span', { text: suffix }) : null);
}
function availabilityPill(a) {
  return a.available ? h('span', { class: 'pill ok', text: 'Available for this game' }) : h('span', { class: 'pill bad', title: a.reason, text: 'Not for this game' });
}
function sectionHead(title, sub, pill) {
  return h('div', { class: 'row spread wrap', style: { alignItems: 'flex-start' } }, h('div', null, h('h3', { style: { margin: 0 }, text: title }), sub ? h('div', { class: 'muted', style: { fontSize: '13.5px', marginTop: '3px' }, text: sub }) : null), pill || null);
}
// numberInput added (11/10/2026, web UI feedback item 7): some sliders also need a plain text field
// for typing an exact value instead of dragging. Opt in per call so the plain range/field-driven
// sliders elsewhere keep their original look.
// disabled added (11/10/2026, web UI feedback item 8): lets a caller grey out and disable a slider
// (and its number field) when the game cannot use the setting it controls, instead of leaving it
// interactive with no effect.
// onCommit added (12/10/2026, web UI feedback round 3): onInput fires on every pixel of a drag, and most callers
// answered it by re-drawing their whole card, which destroyed the very slider being dragged (so it could not be
// grabbed and slid). A caller that needs a redraw now does it from onCommit, which only fires when the drag is
// released (the range input's own "change" event), and keeps onInput for cheap live updates (a value label).
function slider({ min, max, step, value, onInput, onCommit, format, numberInput, disabled }) {
  // Fixed (11/10/2026, style polish item 3): numberInput used to add the exact-value number field NEXT TO the
  // slider's own read-only `<output>` readout, so the same value showed twice, once in each style. There should
  // be exactly one editable, correctly formatted value display per slider: when numberInput is set, the number
  // field itself is that display and the separate output is skipped; the plain (non-numberInput) sliders used
  // elsewhere keep their single output readout exactly as before.
  const out = numberInput ? null : h('output', { text: format(value) });
  const input = h('input', { type: 'range', min, max, step, value, disabled: !!disabled });
  const fill = () => input.style.setProperty('--fill', ((input.value - min) / (max - min) * 100) + '%');
  fill();
  const setValue = (v, fromTyping) => { input.value = v; if (out) out.textContent = format(v); fill(); if (numField && !fromTyping) numField.value = v; };
  input.addEventListener('input', () => { const v = Number(input.value); setValue(v); onInput(v); });
  if (onCommit) input.addEventListener('change', () => onCommit(Number(input.value)));
  let numField = null;
  if (numberInput) {
    // Fixed (13/10/2026, web UI feedback): this was type=number, which refuses or rewrites partial decimals such
    // as ".3" or "0," while typing (and depends on the keyboard locale). A text field with a decimal keyboard hint
    // accepts both "." and "," and is never rewritten while the user is typing; it is tidied on Enter or blur.
    numField = h('input', { type: 'text', inputmode: 'decimal', value, disabled: !!disabled, 'aria-label': 'Exact value', style: { width: '76px', flex: 'none' } });
    numField.addEventListener('input', () => {
      const raw = numField.value.trim().replace(',', '.');
      if (raw === '' || raw === '.') return;
      let v = Number(raw);
      if (Number.isNaN(v)) return;
      v = clamp(v, min, max);
      if (step) v = Math.round(v / step) * step;
      v = Math.round(v * 1000) / 1000;
      setValue(v, true);
      onInput(v);
    });
    // a typed value is only committed (and the caller's card redrawn) on Enter or when the field loses focus, so
    // typing never rebuilds the field under the cursor
    numField.addEventListener('change', () => { numField.value = input.value; if (onCommit) onCommit(Number(input.value)); });
    numField.addEventListener('blur', () => { numField.value = input.value; });
  }
  return h('div', { class: 'range' }, input, numField, out);
}

// ------------------------------------------------------------------ this program's own features
// Renamed from renderExtras (11/10/2026, web UI feedback item 17): these cards no longer render their own
// "Extras" view. Each one is still built exactly as before, but is now handed to yaoCardsForSection() by
// renderRandomizerContent(), which places it inside the native settings section it actually belongs to.
function buildYaoCards() {
  const y = S.yao; const f = S.rom.features;
  const save = (rerender) => { persist(); if (rerender) rerender(); };

  // --- shiny
  const shinyCard = (() => {
    const big = h('div', { class: 'big-number' });
    const odds = h('div', { class: 'muted' });
    const sparks = h('div', { class: 'shiny-demo' });
    const draw = () => {
      big.textContent = fmtPct(y.shinyPercent) + '%';
      odds.textContent = y.shinyPercent <= 0 ? 'Off: the game keeps its normal shiny odds.' : (y.shinyPercent >= 100 ? 'Every Pokemon is shiny.' : 'About 1 Pokemon in ' + Math.max(1, Math.round(100 / y.shinyPercent)) + ' is shiny.');
      sparks.replaceChildren(...Array.from({ length: Math.min(14, Math.ceil(y.shinyPercent / 7)) }, (_, i) => h('span', { class: 'spark', style: { left: (4 + Math.random() * 90) + '%', top: (Math.random() * 80) + '%', animationDelay: (i * 0.25) + 's' } })));
    };
    draw();
    // card-disabled + slider(disabled:) added (11/10/2026, web UI feedback item 8): the slider used to
    // stay fully draggable even when f.shiny.available was false, letting you set a value the game can
    // never use. It is now greyed out and non-interactive for those games.
    return h('div', { class: 'card stack' + (f.shiny.available ? '' : ' card-disabled') },
      sectionHead('Real shiny chance', 'Wild, static, gift, egg and trainer Pokemon. 0.1 steps.', availabilityPill(f.shiny)),
      h('div', { class: 'row spread', style: { alignItems: 'flex-end' } }, big, sparks),
      slider({ min: 0, max: 100, step: 0.1, value: y.shinyPercent, format: (v) => fmtPct(v) + '%', numberInput: true, disabled: !f.shiny.available, onInput: (v) => { y.shinyPercent = v; save(); draw(); } }),
      odds,
      !f.shiny.available ? reasonNotice('Shiny patch unavailable for this game.', f.shiny.reason, 'The setting is ignored for this game.') : h('div', { class: 'faint', style: { fontSize: '13px' }, text: 'This changes the game\'s program code, so you confirm it before the run. A shiny made this way is shiny only inside the patched game.' }),
    );
  })();

  // --- accumulative No Premature Evolutions card (15/12/2026)
  const prematureEvosCard = (() => {
    const box = h('div', { class: 'stack' });
    const SCOPES = [
      ['noPrematureEvosWild', 'Wild Pokemon'],
      ['noPrematureEvosRegularTrainers', 'Regular trainers'],
      ['noPrematureEvosBossTrainers', 'Boss & important trainers'],
      ['noPrematureEvosStatic', 'Static & gift Pokemon']
    ];
    const draw = () => {
      const allTrainersOn = !!(y.noPrematureEvosRegularTrainers && y.noPrematureEvosBossTrainers);
      const anyOn = SCOPES.some(([k]) => !!y[k]);
      box.replaceChildren(
        h('div', { class: 'row wrap' },
          h('button', { class: 'chip' + (allTrainersOn ? ' on' : ''), type: 'button', text: 'All trainers', onclick: () => {
            const next = !allTrainersOn;
            y.noPrematureEvosRegularTrainers = next;
            y.noPrematureEvosBossTrainers = next;
            S.values.banPrematureEvos = !!(y.noPrematureEvosWild || next);
            save(); draw();
          } }),
          ...SCOPES.map(([k, label]) => h('button', { class: 'chip' + (y[k] ? ' on' : ''), type: 'button', text: label, onclick: () => {
            y[k] = !y[k];
            S.values.banPrematureEvos = !!(y.noPrematureEvosWild || y.noPrematureEvosRegularTrainers || y.noPrematureEvosBossTrainers);
            save(); draw();
          } }))),
        h('div', { class: 'faint', style: { fontSize: '13px' }, text: anyOn
          ? 'Only Pokemon that can legally exist at the slot\'s level will be chosen in the selected scopes (respects the trainer evolution level modifier; overridden in wilds if Same Evolution Stage or Keep Relations is active).'
          : 'Off for all scopes: fully evolved Pokemon can appear at any level.' }));
    };
    draw();
    return h('div', { class: 'card stack' },
      sectionHead('No Premature Evolutions', 'Prevent low-level slots from rolling evolved Pokemon below their evolution level. Combine any scopes.'),
      box);
  })();

  // --- locke
  const lockeCard = (() => {
    const box = h('div', { class: 'stack' });
    const REPLACEMENTS = [
      [25, 'Hyper Potion'], [26, 'Super Potion'], [24, 'Max Potion'],
      [23, 'Full Restore'], [2, 'Ultra Ball'], [50, 'Rare Candy']
    ];
    const draw = () => {
      const randItems = S.values.fieldItemsMod && S.values.fieldItemsMod !== 'UNCHANGED';
      const chosen = Array.isArray(y.lockeReviveReplacements) && y.lockeReviveReplacements.length ? y.lockeReviveReplacements : [25];
      const repSection = y.locke === 'full' ? (randItems
        ? h('div', { class: 'notice', text: 'Random field items is active: revive items (including scripted NPC gifts) will be replaced with random items.' })
        : h('div', { class: 'stack' },
            h('label', { class: 'field', text: 'Replace revive items with (pick 1 or more)' }),
            h('div', { class: 'row wrap' }, ...REPLACEMENTS.map(([id, label]) =>
              h('button', { class: 'chip' + (chosen.includes(id) ? ' on' : ''), type: 'button', text: label, onclick: () => {
                const next = chosen.includes(id) ? chosen.filter((x) => x !== id) : [...chosen, id];
                y.lockeReviveReplacements = next.length ? next : [25];
                save(); draw();
              } }))))) : null;
      box.replaceChildren(
        segControl([{ value: 'none', label: 'Off' }, { value: 'soft', label: 'Soft-locke' }, { value: 'full', label: 'Locke' }], y.locke, (v) => { y.locke = v; save(); draw(); }, false),
        h('div', { class: 'muted', style: { fontSize: '14px' }, text: y.locke === 'none' ? 'Normal rules.' : y.locke === 'soft' ? 'Pokemon Centers and whiting out no longer revive fainted Pokemon. Revive items stay.' : 'Like Soft-locke, and revival items are removed from shops, field items, pickup, and scripted NPC gifts (Gen 5).' }),
        repSection,
        y.locke !== 'none' && !f.lockeCenters.available ? reasonNotice('Pokemon Center changes are unavailable for this game.', f.lockeCenters.reason, 'Only the item rules apply.') : null,
        y.locke !== 'none' ? h('div', { class: 'faint', style: { fontSize: '13px' }, text: 'In Gen 5 (BW/BW2/Boundless Black 2), scripted NPC revive gifts are also replaced. A fainted Pokemon left in a PC box is still restored when taken out, so a dead Pokemon must stay boxed.' }) : null);
    };
    draw();
    const lockePill = f.lockeCenters.available ? availabilityPill(f.lockeCenters) : h('span', { class: 'pill warn', title: f.lockeCenters.reason, text: 'Items only for this game' });
    return h('div', { class: 'card stack' }, sectionHead('Locke rules (experimental)', 'Fainted means gone. Experimental: not fully validated in gameplay.', lockePill), box);
  })();

  // --- egg box
  const eggCard = (() => {
    const e = y.eggBox; const box = h('div', { class: 'stack' });
    const eggCount = h('span', { class: 'mono', style: { color: 'var(--cyan)' }, text: e.count || 'off' });
    const draw = () => {
      eggCount.textContent = e.count || 'off';
      box.replaceChildren(
        h('div', { class: 'row spread' }, h('span', { class: 'muted', text: 'Number of eggs' }), eggCount),
        // disabled added (11/10/2026, web UI feedback item 8): this slider stayed interactive even when
        // f.eggBox.available was false, letting you configure eggs the game can never deliver.
        slider({ min: 0, max: 90, step: 1, value: e.count, format: (v) => v === 0 ? 'off' : String(v), disabled: !f.eggBox.available, onInput: (v) => { e.count = v; save(); eggCount.textContent = v || 'off'; }, onCommit: () => draw() }),
        e.count > 0 ? h('div', { class: 'stack' },
          h('div', null, h('label', { class: 'field', text: 'Legendary Pokemon' }), segControl([{ value: 'any', label: 'Allowed' }, { value: 'none', label: 'None' }, { value: 'only', label: 'Only legendaries' }], e.legendary, (v) => { e.legendary = v; save(); draw(); }, false)),
          h('div', null, h('label', { class: 'field', text: 'Length of the evolution line (none chosen = any)' }), h('div', { class: 'row wrap' }, ...[1, 2, 3].map((n) => h('button', { class: 'chip' + (e.stages.includes(n) ? ' on' : ''), type: 'button', text: n === 1 ? 'Does not evolve' : n + ' stages', onclick: () => { e.stages = e.stages.includes(n) ? e.stages.filter((x) => x !== n) : [...e.stages, n].sort(); save(); draw(); } })))),
          h('div', { class: 'row wrap' },
            h('button', { class: 'chip' + (e.basicOnly ? ' on' : ''), type: 'button', text: 'Only Pokemon that do not evolve from another', onclick: () => { e.basicOnly = !e.basicOnly; save(); draw(); } }),
            h('button', { class: 'chip' + (e.duplicates ? ' on' : ''), type: 'button', text: 'Allow the same species twice', onclick: () => { e.duplicates = !e.duplicates; save(); draw(); } })),
          (() => {
            const pool = S.species.filter((s) => !s.form && (e.legendary === 'any' || (e.legendary === 'only') === s.legendary) && (!e.basicOnly || s.basic) && (!e.stages.length || e.stages.includes(Math.min(3, s.stages))));
            return h('div', { class: 'faint', style: { fontSize: '13px' }, text: pool.length + ' Pokemon of this game pass these filters.' + (!e.duplicates && pool.length < e.count ? ' The box will have ' + pool.length + ' eggs.' : '') });
          })(),
          !f.eggBox.available ? reasonNotice('Egg box is unavailable for this game.', f.eggBox.reason) : h('div', { class: 'faint', style: { fontSize: '13px' }, text: 'In Emerald the egg woman of Lavaridge Town hands them all over in one conversation: first the party, then the PC boxes, starting at the box that is open. A game cannot choose the boxes, so keep room: an egg is lost if every box is full.' }),
        ) : null);
    };
    draw();
    return h('div', { class: 'card stack' + (f.eggBox.available ? '' : ' card-disabled') }, sectionHead('Egg box', 'A box of randomized eggs, delivered by the game.', availabilityPill(f.eggBox)), box);
  })();

  // --- NPC gift items & berry filter (18/12/2026)
  const npcGiftsCard = (() => {
    const box = h('div', { class: 'stack' });
    const draw = () => {
      const cur = y.npcGiftItemsMode || 'tms_only';
      const sw = h('input', { type: 'checkbox', checked: !!y.allowBerriesInBadItems, onchange: (e) => { y.allowBerriesInBadItems = e.target.checked; save(); } });
      const berryToggle = h('div', { class: 'opt', style: { marginTop: '6px' } },
        h('div', { class: 'name' },
          h('span', { class: 't', text: 'Keep berries allowed when Ban Bad Items is on' }),
          infoButton('Ban Bad Items still removes Mail, Mulch, Contest Scarves and junk, while keeping Berries in the random pool.', 'options/items.html#allowBerriesInBadItems')),
        h('label', { class: 'switch' }, sw, h('span', { class: 'track' }), h('span', { class: 'thumb' })));
      box.replaceChildren(
        h('div', { class: 'opt' },
          h('div', { class: 'name' },
            h('span', { class: 't', text: 'NPC gift items' }),
            infoButton('Controls which scripted NPC item gifts are randomized when field items are randomized. Key Items, HMs, tutorial Poke Balls, and Boundless Black 2 Wii/QoL items are always protected.', 'options/items.html#npcGiftItemsMode')),
          segControl([
            { value: 'tms_only', label: 'Only TMs' },
            { value: 'all', label: 'All' },
            { value: 'items_only', label: 'Only items' },
            { value: 'off', label: 'Off' },
          ], cur, (v) => { y.npcGiftItemsMode = v; save(); draw(); }, false)),
        berryToggle);
    };
    draw();
    return h('div', { class: 'card stack' },
      sectionHead('NPC gift items & Berries', 'Control scripted NPC gifts and separate Berries from Mail when Ban Bad Items is active.'),
      box);
  })();

  // --- shops
  const shopCard = (() => {
    const box = h('div', { class: 'stack' });
    // Reads the loaded game's own price limits instead of a hardcoded range (11/10/2026, web UI
    // feedback item 14): ShopPriceLimits.java already knows Gen 1 goes up to 999999 with no step, Gen 2
    // to 4 go 1 to 65535 with no step, and Gen 5 to 7 are multiples of 10 up to 655350.
    const priceLimits = f.shopPriceLimits || { min: 1, max: 999999, step: 1 };
    const normalizePrice = (v) => {
      v = clamp(Math.round(Number(v)) || priceLimits.min, priceLimits.min, priceLimits.max);
      if (priceLimits.step > 1) v = Math.min(Math.ceil(v / priceLimits.step) * priceLimits.step, priceLimits.max);
      return v;
    };
    const draw = () => {
      const rows = y.shopItems.map((it, i) => h('tr', null,
        h('td', { style: { width: '62%' } }, itemButton(it.id, (id) => { it.id = id; save(); draw(); })),
        h('td', null, h('input', { type: 'number', min: priceLimits.min, max: priceLimits.max, step: priceLimits.step, value: it.price, 'aria-label': 'Price', onchange: (ev) => { it.price = normalizePrice(ev.target.value); save(); draw(); } })),
        h('td', { style: { width: '40px' } }, h('button', { class: 'icon-btn', type: 'button', 'aria-label': 'Remove', onclick: () => { y.shopItems.splice(i, 1); save(); draw(); } }, icon('x')))));
      const prot = h('div', { class: 'row wrap' }, ...y.protectedItems.map((id, i) => h('span', { class: 'chip on' }, h('span', { 'data-no-i18n': true, text: itemName(id) }), h('button', { class: 'infobtn', type: 'button', style: { color: '#04121a', borderColor: '#04121a' }, 'aria-label': 'Remove', onclick: () => { y.protectedItems.splice(i, 1); save(); draw(); }, text: '×' }))),
        h('button', { class: 'chip', type: 'button', onclick: () => openPicker({ title: 'Keep this item in place', items: S.items, label: (s) => s.name, sub: (s) => '#' + s.id, placeholder: 'Search', onPick: (s) => { if (!y.protectedItems.includes(s.id)) { y.protectedItems.push(s.id); save(); draw(); } } }) }, icon('plus'), 'Add an item'));
      box.replaceChildren(
        // Wording clarified (11/10/2026, web UI feedback item 16): 64 is how many new items can be
        // added, not a cap on the shop's total size.
        // Example text added (11/10/2026, upstream options review item 7): this feature replaces upstream's
        // "Add Cheap Rare Candies" checkbox, which is now hidden from this interface.
        h('div', null, h('label', { class: 'field', text: 'Add up to 64 extra items to every regular shop (e.g. add Rare Candy at a cheap price)' }),
          y.shopItems.length ? h('table', { class: 'table' }, h('thead', null, h('tr', null, h('th', { text: 'Item' }), h('th', { text: 'Price' }), h('th'))), h('tbody', null, rows)) : h('div', { class: 'muted', text: 'None. Rare Candy for 10 and Ability Capsule for 5000 are popular choices.' }),
          h('div', { style: { marginTop: '10px' } }, h('button', { class: 'btn small', type: 'button', disabled: y.shopItems.length >= 64, onclick: () => openPicker({ title: 'Add an item to the shops', items: S.items, label: (s) => s.name, sub: (s) => '#' + s.id, onPick: (s) => { y.shopItems.push({ id: s.id, price: normalizePrice(100) }); save(); draw(); } }) }, icon('plus'), 'Add an item'))),
        f.shopsRandomizable === false ? h('div', { class: 'notice note', text: 'In this game, the "Shops" randomization above has nothing to change: it never touches the regular shops, and this game has no other shops it can change. Your extra shop items below still work.' }) : null,
        !f.shopsResizable ? h('div', { class: 'notice note', text: 'Regular Poke Marts keep their stock size. Your extra items replace less important items there, never everyday supplies. The secondary-shop stock-size option is separate.' }) : null,
        (() => {
          const random = S.values.shopItemsMod === 'RANDOM';
          const shopLimit = f.randomShopSizeLimit ?? (f.shopsResizable === false ? 0 : 30);
          const usable = random && shopLimit > 0 && f.shopsRandomizable !== false;
          const makeSizeRow = (label, key, note) => {
            const on = (y[key] || 0) > 0;
            const out = h('output', { class: 'mono', style: { color: 'var(--cyan)' }, text: String(Math.min(y[key] || 0, shopLimit || 30)) });
            const sw = h('input', { type: 'checkbox', 'aria-label': label, disabled: !usable });
            sw.checked = on;
            sw.addEventListener('change', () => { y[key] = sw.checked ? Math.min(8, shopLimit) : 0; save(); draw(); });
            return h('div', { class: 'stack', style: { gap: '6px' } },
              h('div', { class: 'opt' }, h('div', { class: 'name' }, h('span', { class: 't', text: label }), infoButton(note)), h('label', { class: 'switch' }, sw, h('span', { class: 'track' }), h('span', { class: 'thumb' }))),
              on && usable ? h('div', null, h('div', { class: 'row spread' }, h('span', { class: 'muted', text: label }), out),
                slider({ min: 1, max: shopLimit, step: 1, value: Math.min(shopLimit, y[key]), format: (v) => String(v), numberInput: true, onInput: (v) => { y[key] = v; out.textContent = String(v); save(); } })) : null);
          };
          return h('div', { class: 'stack', style: { paddingTop: '8px', borderTop: '1px solid var(--line)', gap: '10px' } },
            h('label', { class: 'field', text: 'Stock sizes (when Shops is set to Random)' }),
            makeSizeRow('Items per secondary item shop', 'shopItemCount', 'Controls how many items non-TM secondary clerks (department stores, market stalls, secondary Poke Mart clerks) hold. Regular Poke Marts keep their stock size.'),
            makeSizeRow('Items per TM shop', 'tmShopItemCount', 'Controls how many TMs dedicated TM clerks sell, independently from regular item clerks.'),
            !random ? h('div', { class: 'faint', style: { fontSize: '12.5px' }, text: 'Set Shops above to Random to adjust secondary item and TM clerk stock sizes.' }) : null);
        })(),
        h('div', null, h('label', { class: 'field', text: 'Keep these items in place when shops are randomized' }), prot));
    };
    draw();
    return h('div', { class: 'card stack' }, sectionHead('Shops', 'Stock sizes for item clerks and TM clerks, your own extra items, and items that must not move.'), box);
  })();

  // --- TM scope (15/10/2026, v1.1.0)
  const tmScopeCard = (() => {
    const box = h('div', { class: 'stack' });
    const notes = { follow: 'TMs in shops and on the floor follow the Field items and Shops options above.', none: 'No TM item is ever changed, even when the options above randomize the other items.', shops: 'Only the TMs sold in shops are randomized (which TM each slot holds), whatever the options above say.', floor: 'Only the TMs lying on the floor are randomized, whatever the options above say.', both: 'The TMs in shops and on the floor are randomized, whatever the options above say.' };
    const draw = () => {
      box.replaceChildren(
        segControl([{ value: 'follow', label: 'As the options above' }, { value: 'none', label: 'None' }, { value: 'shops', label: 'Shops only' }, { value: 'floor', label: 'Floor only' }, { value: 'both', label: 'Shops and floor' }], y.tmScope, (v) => { y.tmScope = v; save(); draw(); }, false),
        h('div', { class: 'muted', style: { fontSize: '14px' }, text: notes[y.tmScope] }),
        h('div', { class: 'faint', style: { fontSize: '13px' }, text: 'This is about which TM item is sold or found (TM28 or TM50), not about which move a TM teaches (that is in the Moves section).' }));
    };
    draw();
    return h('div', { class: 'card stack' }, sectionHead('TM items', 'Choose where TMs are randomized, independently of the other items.'), box);
  })();

  // --- global level modifier (15/10/2026, v1.1.0; live boss level caps added 03/12/2026)
  const levelCard = (() => {
    const box = h('div', { class: 'stack' });
    const vanillaAnchor = () => {
      const bosses = (S.progress || []);
      let minChamp = Infinity, maxFirstLeague = 0, bossAny = 0;
      bosses.forEach((b) => {
        const nm = String(b.name || '').toLowerCase();
        if (b.tier === 'league') {
          if ((nm.includes('champion') || nm.includes('campe')) && b.level >= 20 && b.level < minChamp) {
            minChamp = b.level;
          }
          if (b.level <= 80 && b.level > maxFirstLeague) maxFirstLeague = b.level;
        }
        if ((b.tier === 'gym' || b.tier === 'boss' || b.tier === 'evil' || b.tier === 'league') && b.level <= 80 && b.level > bossAny) {
          bossAny = b.level;
        }
      });
      if (minChamp !== Infinity) return minChamp;
      if (maxFirstLeague >= 20) return maxFirstLeague;
      if (bossAny >= 20) return bossAny;
      return 60;
    };
    const scaleTarget = (level, targetLeague, shape, anchor) => {
      const lv = clamp(level, 1, 100);
      if (lv <= 5) return lv;
      const a = clamp(anchor || 60, 20, 99);
      const tgt = clamp(targetLeague || 85, 30, 100);
      if (lv <= a) {
        const t = (lv - 5) / (a - 5);
        const exp = shape === 'steep' ? 0.7 : shape === 'balanced' ? 1.0 : 1.5;
        return clamp(Math.round(lv + (tgt - a) * Math.pow(t, exp)), 1, 100);
      }
      const u = (lv - a) / Math.max(1, 100 - a);
      return clamp(Math.round(tgt + u * (100 - tgt)), 1, 100);
    };
    const vanillaHardCaps = () => {
      const romName = String(S.rom?.name || '').toLowerCase();
      if (romName.includes('boundless')) return [14, 20, 27, 33, 37, 44, 53, 57, 74];
      const gyms = (S.progress || []).filter((b) => b.tier === 'gym').map((b) => b.level).sort((a, b) => a - b);
      const uniq = [];
      gyms.forEach((lv) => { if (!uniq.length || lv > uniq[uniq.length - 1]) uniq.push(lv); });
      const ch = vanillaAnchor();
      if (ch >= 20 && (!uniq.length || ch > uniq[uniq.length - 1])) uniq.push(ch);
      return uniq.length ? uniq : [15, 21, 28, 34, 38, 45, 53, 58, 74];
    };
    const scaleHardCaps = (level, vCaps, cCaps) => {
      const lv = clamp(level, 1, 100);
      if (lv <= 5 || !vCaps.length || !cCaps.length) return lv;
      const n = Math.min(vCaps.length, cCaps.length);
      for (let k = 0; k < n; k++) {
        if (lv <= vCaps[k]) {
          const prevV = k === 0 ? 5 : vCaps[k - 1];
          const prevC = k === 0 ? 5 : cCaps[k - 1];
          const t = (lv - prevV) / Math.max(1, vCaps[k] - prevV);
          return clamp(Math.round(prevC + t * (cCaps[k] - prevC)), 1, 100);
        }
      }
      const lastV = vCaps[n - 1], lastC = cCaps[n - 1];
      const u = (lv - lastV) / Math.max(1, 100 - lastV);
      return clamp(Math.round(lastC + u * (100 - lastC)), 1, 100);
    };
    const scale = (level) => {
      if (!globalLevelsOn()) return clamp(level, 1, 100);
      const m = y.levelModifierMode || 'percent';
      if (m === 'target_league') return scaleTarget(level, y.levelTargetLeague ?? 85, y.levelCurveShape || 'gentle', vanillaAnchor());
      if (m === 'hard_caps') return scaleHardCaps(level, vanillaHardCaps(), y.levelCustomCaps || []);
      if (m === 'flat') return clamp(level + (y.levelFlatDelta || 0), 1, 100);
      return clamp(Math.round(level * (1 + (y.levelModifier || 0) / 100)), 1, 100);
    };
    const tightenSample = (team, maxSpread) => {
      const ace = Math.max(...team), min = Math.min(...team);
      if (maxSpread < 0 || ace - min <= maxSpread) return team;
      const floor = Math.max(1, ace - maxSpread);
      return team.map((lv) => maxSpread === 0 ? ace : clamp(Math.round(floor + ((lv - min) / (ace - min)) * (ace - floor)), 1, ace));
    };
    const draw = () => {
      const on = globalLevelsOn();
      const mode = y.levelModifierMode || 'percent';
      const anchor = vanillaAnchor();
      const toggle = h('input', { type: 'checkbox', 'aria-label': 'Overall level modifier' });
      toggle.checked = on;
      toggle.addEventListener('change', () => {
        y._levelOn = toggle.checked;
        if (toggle.checked) {
          if (!y.levelModifierMode || y.levelModifierMode === 'percent') {
            y.levelModifierMode = 'target_league';
            y.levelTargetLeague = clamp(Math.max(85, anchor + 10), 30, 100);
            y.levelCurveShape = y.levelCurveShape || 'gentle';
          }
          clearIndividualLevelFlags();
        } else {
          y.levelModifierMode = 'percent';
          y.levelModifier = 0;
          y.levelFlatDelta = 0;
        }
        save(); renderRandomizerContent();
      });

      const modePills = segControl([
        { value: 'target_league', label: 'Target League' },
        { value: 'flat', label: 'Flat +Levels' },
        { value: 'percent', label: 'Percentage %' },
      ], mode === 'hard_caps' ? 'target_league' : mode, (v) => {
        y._levelOn = true;
        y.levelModifierMode = v;
        if (v === 'percent' && y.levelModifier === 0) y.levelModifier = 20;
        if (v === 'flat' && (y.levelFlatDelta || 0) === 0) y.levelFlatDelta = 4;
        if (v === 'target_league' && !y.levelTargetLeague) y.levelTargetLeague = clamp(Math.max(85, anchor + 10), 30, 100);
        clearIndividualLevelFlags();
        save(); draw(); S.refreshMegaLevel?.();
      });

      const value = h('span', { class: 'mono', style: { color: 'var(--cyan)' } });
      const example = h('div', { class: 'faint', style: { fontSize: '13px' } });
      const hardCapsBox = h('div', { class: 'row wrap', style: { gap: '6px', marginTop: '4px' } });
      const capsBox = h('div', { class: 'row wrap', style: { gap: '6px', marginTop: '6px' } });

      const update = () => {
        const m = y.levelModifierMode || 'percent';
        if (m === 'target_league') {
          const tgt = y.levelTargetLeague ?? 85;
          value.textContent = 'Lv ' + tgt + ' (vanilla: Lv ' + anchor + ')';
          example.textContent = 'Smoothly stretches Lv 5..' + anchor + ' to Lv 5..' + tgt + ' (' + (y.levelCurveShape || 'gentle') + ' curve). Lv 15 -> ' + scale(15) + ', Lv 40 -> ' + scale(40) + ', Lv ' + anchor + ' -> ' + scale(anchor) + '.';
        } else if (m === 'hard_caps') {
          const cc = y.levelCustomCaps || [];
          value.textContent = cc.length ? cc.join(' / ') : '';
          example.textContent = 'Sets each Gym and League hard cap directly and smoothly scales every trainer, wild, and static Pokemon between milestones.';
        } else if (m === 'flat') {
          const d = y.levelFlatDelta || 0;
          const sgn = (d >= 0 ? '+' : '') + d;
          value.textContent = sgn + ' levels';
          example.textContent = 'Adds ' + sgn + ' levels uniformly so gaps between consecutive trainers never widen. Lv 15 -> ' + scale(15) + ', Lv 50 -> ' + scale(50) + '.';
        } else {
          const percent = (y.levelModifier >= 0 ? '+' : '') + y.levelModifier + '%';
          value.textContent = percent;
          example.textContent = 'Example: ' + percent + ' changes level 50 to level ' + scale(50) + '.';
        }
        const bosses = (S.progress || []).filter((it) => it.tier === 'gym' || it.tier === 'league' || it.tier === 'evil' || it.tier === 'boss');
        const vHard = vanillaHardCaps();
        const removed = !!y.removeNativeLevelCaps;
        hardCapsBox.replaceChildren();
        vHard.forEach((origCap, idx) => {
          const scaledCap = removed ? 100 : scale(origCap);
          const lbl = idx === vHard.length - 1 ? 'League' : ('Gym ' + (idx + 1));
          const suffix = removed ? ' (removed)' : (on && scaledCap !== origCap ? ' (was ' + origCap + ')' : '');
          hardCapsBox.append(h('span', { class: 'pill', style: { fontSize: '12px', borderColor: 'rgba(38,230,255,0.45)', color: 'var(--cyan)' }, 'data-no-i18n': true, text: lbl + ': Lv ' + scaledCap + suffix }));
        });
        capsBox.replaceChildren();
        if (bosses.length) {
          bosses.forEach((b) => {
            const newLvl = scale(b.level);
            capsBox.append(h('span', { class: 'pill', style: { fontSize: '12px' }, 'data-no-i18n': true, text: b.name + ': Lv ' + newLvl + (on && newLvl !== b.level ? ' (was ' + b.level + ')' : '') }));
          });
        }
      };
      update();

      let modeControls = null;
      if (on) {
        let controlBody;
        if (mode === 'target_league') {
          const curvePills = segControl([
            { value: 'gentle', label: 'Gentle Start' },
            { value: 'balanced', label: 'Balanced' },
            { value: 'steep', label: 'Steep Early' },
          ], y.levelCurveShape || 'gentle', (v) => {
            y.levelCurveShape = v; save(); draw(); S.refreshMegaLevel?.();
          });
          controlBody = h('div', { class: 'stack', style: { gap: '8px' } },
            h('div', { class: 'row spread' }, h('span', { class: 'muted', text: 'Target Champion / League level' }), value),
            slider({ min: 30, max: 100, step: 1, value: y.levelTargetLeague ?? 85, format: (v) => 'Lv ' + v, numberInput: true, onInput: (v) => {
              y._levelOn = true; y.levelTargetLeague = v; clearIndividualLevelFlags(); update(); save(); S.refreshMegaLevel?.();
            } }),
            h('div', { class: 'opt' }, h('div', { class: 'name' }, h('span', { class: 't', text: 'Curve shape' }),
              infoButton('Gentle Start keeps early Gyms close to vanilla and ramps smoothly into late game. Balanced stretches linearly. Steep Early boosts early and mid-game harder.', 'options/general.html#levelModifier')), curvePills));
        } else if (mode === 'hard_caps') {
          const vc = vanillaHardCaps();
          if (!Array.isArray(y.levelCustomCaps) || y.levelCustomCaps.length !== vc.length) {
            y.levelCustomCaps = vc.slice();
          }
          const grid = h('div', { style: { display: 'grid', gridTemplateColumns: 'repeat(auto-fill, minmax(92px, 1fr))', gap: '8px' } });
          vc.forEach((origCap, idx) => {
            const lbl = idx === vc.length - 1 ? 'League' : ('Gym ' + (idx + 1));
            const inp = h('input', { type: 'number', min: 1, max: 100, value: y.levelCustomCaps[idx] ?? origCap, style: { width: '100%', padding: '6px 8px', borderRadius: '8px', border: '1px solid var(--border)', background: 'var(--bg-2, #121526)', color: 'var(--text)', fontFamily: 'var(--mono)' } });
            inp.addEventListener('input', () => {
              const v = clamp(Number(inp.value) || origCap, 1, 100);
              y.levelCustomCaps[idx] = v;
              clearIndividualLevelFlags(); update(); save(); S.refreshMegaLevel?.();
            });
            grid.append(h('div', { class: 'stack', style: { gap: '3px' } },
              h('span', { class: 'faint', style: { fontSize: '11.5px', fontWeight: '600' }, text: lbl + ' (v:' + origCap + ')' }), inp));
          });
          const resetBtn = h('button', { class: 'btn-ghost', type: 'button', style: { fontSize: '12px', padding: '4px 10px' }, text: 'Reset to vanilla' });
          resetBtn.addEventListener('click', () => { y.levelCustomCaps = vc.slice(); save(); draw(); S.refreshMegaLevel?.(); });
          const isBoundless = String(S.rom?.name || '').toLowerCase().includes('boundless');
          const hardNote = isBoundless
            ? h('div', { class: 'faint', style: { fontSize: '12.5px', color: 'var(--cyan)' }, text: 'Boundless Black 2 enforces these exact hard caps natively in-game (unskippable).' })
            : (f.hardLevelCaps && f.hardLevelCaps.available ? (() => {
                const hcSw = h('input', { type: 'checkbox', checked: !!y.hardLevelCaps, onchange: (e) => { y.hardLevelCaps = e.target.checked; save(); } });
                return h('div', { class: 'opt' },
                  h('div', { class: 'name' }, h('span', { class: 't', text: 'Enforce these hard caps in-game (unskippable)' }),
                    infoButton('Patches battle EXP, Rare Candy and Daycare so Pokemon cannot pass each boss cap.', 'level-caps.html')),
                  h('label', { class: 'switch' }, hcSw, h('span', { class: 'track' }), h('span', { class: 'thumb' })));
              })() : null);
          controlBody = h('div', { class: 'stack', style: { gap: '8px' } },
            h('div', { class: 'row spread' }, h('span', { class: 'muted', text: 'Direct Gym & League hard level caps' }), resetBtn),
            grid, hardNote);
        } else if (mode === 'flat') {
          controlBody = h('div', { class: 'stack', style: { gap: '6px' } },
            h('div', { class: 'row spread' }, h('span', { class: 'muted', text: 'Add flat levels' }), value),
            slider({ min: -50, max: 50, step: 1, value: y.levelFlatDelta || 0, format: (v) => (v >= 0 ? '+' : '') + v, numberInput: true, onInput: (v) => {
              y._levelOn = true; y.levelFlatDelta = v; clearIndividualLevelFlags(); update(); save(); S.refreshMegaLevel?.();
            } }));
        } else {
          controlBody = h('div', { class: 'stack', style: { gap: '6px' } },
            h('div', { class: 'row spread' }, h('span', { class: 'muted', text: 'Change every level by' }), value),
            slider({ min: -90, max: 300, step: 1, value: y.levelModifier, format: (v) => (v >= 0 ? '+' : '') + v + '%', numberInput: true, onInput: (v) => {
              y._levelOn = true; y.levelModifier = v; clearIndividualLevelFlags(); update(); save(); S.refreshMegaLevel?.();
            } }));
        }
        const wildToggle = h('input', { type: 'checkbox', 'aria-label': 'Also scale wild and static Pokemon' });
        wildToggle.checked = y.levelScaleWildAndStatic !== false;
        wildToggle.addEventListener('change', () => { y.levelScaleWildAndStatic = wildToggle.checked; save(); });
        modeControls = h('div', { class: 'stack', style: { gap: '10px', marginTop: '4px' } },
          h('div', { class: 'opt' }, h('div', { class: 'name' }, h('span', { class: 't', text: 'Scaling mode' }),
            infoButton('Target League stretches Lv 5..vanilla Champion smoothly to your chosen League level (up to 100). Flat +Levels adds a fixed offset so trainer-to-trainer gaps never widen. Percentage % applies a classic percentage boost.', 'options/general.html#levelModifier')), modePills),
          controlBody,
          example,
          h('div', { class: 'opt' }, h('div', { class: 'name' }, h('span', { class: 't', text: 'Also scale wild & static Pokemon' }),
            infoButton('When on, wild encounters, static Pokemon, gifts and Totems follow the exact same curve. Turn off to scale only trainers and hard level caps while keeping wild grass and statics vanilla.', 'options/general.html#levelModifier')),
            h('label', { class: 'switch' }, wildToggle, h('span', { class: 'track' }), h('span', { class: 'thumb' }))));
      }

      // Independent trainer team level spread control (works with or without overall level modifier).
      const spreadOn = y.trainerMaxLevelSpread != null && y.trainerMaxLevelSpread >= 0;
      const spreadToggle = h('input', { type: 'checkbox', 'aria-label': 'Tighten trainer team level spread' });
      spreadToggle.checked = spreadOn;
      spreadToggle.addEventListener('change', () => {
        y.trainerMaxLevelSpread = spreadToggle.checked ? 2 : -1;
        save(); draw();
      });
      const spreadPreview = h('div', { class: 'faint', style: { fontSize: '12.5px' }, 'data-no-i18n': true });
      const updateSpreadPreview = () => {
        if (!spreadOn) return;
        const sample = [60, 62, 65, 70];
        const tight = tightenSample(sample, y.trainerMaxLevelSpread);
        spreadPreview.textContent = 'Team preview: [' + sample.join(', ') + '] -> [' + tight.join(', ') + ']';
      };
      updateSpreadPreview();
      const spreadSection = h('div', { class: 'stack', style: { gap: '8px', paddingTop: '10px', borderTop: '1px solid var(--border)' } },
        h('div', { class: 'opt' },
          h('div', { class: 'name' },
            h('span', { class: 't', text: 'Tighten trainer team level spread' }),
            infoButton('Keeps every Pokemon on a trainer team within a chosen maximum level gap below the trainer ace, preserving relative order. Works independently with or without the overall level modifier.', 'options/general.html#trainerMaxLevelSpread')),
          h('label', { class: 'switch' }, spreadToggle, h('span', { class: 'track' }), h('span', { class: 'thumb' }))),
        spreadOn ? h('div', { class: 'stack', style: { gap: '8px' } },
          h('div', { class: 'opt' }, h('div', { class: 'name' }, h('span', { class: 't', text: 'Max gap below ace' }),
            infoButton('Maximum levels any teammate can sit below the trainer ace. 0 makes every Pokemon on the team match the ace level.', 'options/general.html#trainerMaxLevelSpread')),
            segControl([
              { value: '0', label: '0 (equal)' },
              { value: '1', label: '1' },
              { value: '2', label: '2' },
              { value: '3', label: '3' },
              { value: '4', label: '4' },
            ], String(y.trainerMaxLevelSpread), (v) => {
              y.trainerMaxLevelSpread = Number(v); save(); draw();
            })),
          h('div', { class: 'opt' }, h('div', { class: 'name' }, h('span', { class: 't', text: 'Apply team spread to' }),
            infoButton('Choose whether to tighten team level gaps for every trainer in the game or only bosses and important story trainers.', 'options/general.html#trainerMaxLevelSpread')),
            segControl([
              { value: 'all', label: 'All trainers' },
              { value: 'important', label: 'Bosses & important' },
            ], y.trainerSpreadScope || 'all', (v) => {
              y.trainerSpreadScope = v; save(); draw();
            })),
          spreadPreview) : null);

      const isBoundlessRom = String(S.rom?.name || '').toLowerCase().includes('boundless');
      const hasHardCapSupport = isBoundlessRom || !!(f.hardLevelCaps && f.hardLevelCaps.available);
      let removeNativeRow = null;
      if (isBoundlessRom) {
        const rmToggle = h('input', { type: 'checkbox', 'aria-label': 'Remove native in-game hard level caps' });
        rmToggle.checked = !!y.removeNativeLevelCaps;
        rmToggle.addEventListener('change', () => { y.removeNativeLevelCaps = rmToggle.checked; update(); save(); });
        removeNativeRow = h('div', { class: 'opt' },
          h('div', { class: 'name' },
            h('span', { class: 't', text: 'Remove native in-game hard level caps (unlock Lv 100)' }),
            infoButton('Sets all 9 of Boundless Black 2\'s built-in ARM9 hard level caps to Lv 100 from the start of the game (Battle EXP, Rare Candy, and Daycare). Shown only for games with built-in hard level caps.', 'options/general.html#removeNativeLevelCaps')),
          h('label', { class: 'switch' }, rmToggle, h('span', { class: 'track' }), h('span', { class: 'thumb' })));
      }
      box.replaceChildren(
        h('div', { class: 'opt' }, h('div', { class: 'name' }, h('span', { class: 't', text: 'Overall level modifier for all Pokemon and trainers' }),
          infoButton('Scales trainer levels (and optionally wild, static, gift and Totem levels) with a live boss level caps preview and automatic in-game hard level cap substitution. Overrides individual level modifiers.', 'options/general.html#levelModifier')), h('label', { class: 'switch' }, toggle, h('span', { class: 'track' }), h('span', { class: 'thumb' }))),
        modeControls,
        removeNativeRow,
        hasHardCapSupport ? h('div', { class: 'stack', style: { gap: '4px' } },
          h('div', { class: 'faint', style: { fontSize: '12.5px', fontWeight: '600', color: 'var(--cyan)' }, text: isBoundlessRom ? 'In-game hard level caps (unskippable, auto-substituted in ROM):' : 'In-game hard level caps (used when Strict EXP level caps is enabled):' }),
          hardCapsBox) : null,
        (S.progress && S.progress.length) ? h('div', { class: 'stack', style: { gap: '4px' } },
          h('div', { class: 'faint', style: { fontSize: '12.5px', fontWeight: '600' }, text: 'Live boss level caps preview:' }),
          capsBox) : null,
        spreadSection,
        h('div', { class: 'faint', style: { fontSize: '13px' }, text: 'Overrides individual level modifiers when active. Levels stay between 1 and 100; the first rival battle is never raised.' }));
    };
    draw();
    return h('div', { class: 'card stack' }, sectionHead('Overall level modifier', 'Scale levels with a smooth League curve, flat offset, or percentage, plus live boss caps and team spread control.'), box);
  })();

  // --- move modifier (15/10/2026, v1.1.0, Phase 14)
  // Every field of a move, only the ones this game can store (f.moveEdit, from MoveEditCapabilities). An edit keeps
  // just the fields that differ from the move as the game has it; the real values of the move come from /api/moves
  // ("d"). The in-game description of an edited move is rewritten in English and Spanish after randomization.
  const moveEditCard = (() => {
    const box = h('div', { class: 'stack' });
    const cap = f.moveEdit || {};
    const gameTypes = f.types || [];
    const nice = (t) => t.charAt(0) + t.slice(1).toLowerCase().replace(/_/g, ' ');
    const STATUSES = [['NONE', 'None'], ['BURN', 'Burn'], ['PARALYZE', 'Paralysis'], ['FREEZE', 'Freeze'], ['POISON', 'Poison'], ['SLEEP', 'Sleep'], ['CONFUSION', 'Confusion']];
    const STATS = [['NONE', 'None'], ['ATTACK', 'Attack'], ['DEFENSE', 'Defense'], ['SPECIAL_ATTACK', 'Sp. Atk'], ['SPECIAL_DEFENSE', 'Sp. Def'], ['SPEED', 'Speed'], ['ACCURACY', 'Accuracy'], ['EVASION', 'Evasion'], ['ALL', 'All stats']];
    const info = (id) => (S.moves.find((m) => m.id === id) || {}).d || null;
    const draw = () => {
      const rows = y.moveEdits.map((e, i) => {
        const d = info(e.move);
        e.values = e.values || {};
        const val = (key, cur) => (key in e.values ? e.values[key] : cur);
        const set = (key, value, cur) => { if (String(value) === String(cur)) delete e.values[key]; else e.values[key] = value; save(); };
        const num = (label, key, min, max, cur, show, format) => show === false ? null : h('div', null,
          h('div', { class: 'row spread' }, h('span', { class: 'muted', text: label }), h('span', { class: 'faint', style: { fontSize: '12px' }, text: key in e.values ? 'changed (was ' + (format ? format(cur) : cur) + ')' : '' })),
          slider({ min, max, step: 1, value: Number(val(key, cur)), format: (v) => (format ? format(v) : String(v)), numberInput: true, onInput: (v) => set(key, v, cur) , onCommit: () => draw() }));
        const pick = (label, key, options, cur, show) => show === false ? null : h('div', null, h('label', { class: 'field', text: label }),
          (() => { const sel = h('select', { 'aria-label': label }, options.map(([v, l]) => h('option', { value: v, text: l }))); sel.value = val(key, cur); sel.addEventListener('change', () => { set(key, sel.value, cur); draw(); }); return sel; })());
        const head = h('div', { class: 'row spread wrap' }, moveButton(e.move, (id) => { e.move = id; e.values = {}; save(); draw(); }),
          h('button', { class: 'icon-btn', type: 'button', 'aria-label': 'Remove', onclick: () => { y.moveEdits.splice(i, 1); save(); draw(); } }, icon('x')));
        if (!d) return h('div', { class: 'stack', style: { padding: '12px', border: '1px solid var(--line)', borderRadius: '10px' } }, head);
        const neverNow = val('accuracy', d.never ? 'never' : d.accuracy) === 'never';
        const fields = [];
        fields.push(h('div', { class: 'grid two' },
          num('Power', 'power', 0, 255, d.power, cap.power !== false),
          neverNow ? h('div', null, h('label', { class: 'field', text: 'Accuracy' }), h('div', { class: 'muted', text: 'Never misses' })) : num('Accuracy', 'accuracy', 1, 100, d.accuracy, cap.accuracy !== false, (v) => v + '%'),
          num('PP', 'pp', 1, 64, d.pp, cap.pp !== false),
          num('Priority', 'priority', -7, 5, d.priority, !!cap.priority, (v) => (v > 0 ? '+' : '') + v)));
        if (cap.accuracy !== false) {
          const nv = h('input', { type: 'checkbox', 'aria-label': 'Never misses' }); nv.checked = neverNow;
          nv.addEventListener('change', () => { if (nv.checked) set('accuracy', 'never', d.never ? 'never' : d.accuracy); else set('accuracy', Math.max(1, d.accuracy || 100), d.never ? 'never' : d.accuracy); draw(); });
          fields.push(h('div', { class: 'opt' }, h('div', { class: 'name' }, h('span', { class: 't', text: 'Never misses' })), h('label', { class: 'switch' }, nv, h('span', { class: 'track' }), h('span', { class: 'thumb' }))));
        }
        fields.push(h('div', { class: 'grid two' },
          pick('Type', 'type', gameTypes.map((t) => [t, nice(t)]), d.type, !!cap.type && gameTypes.length > 0),
          pick('Category', 'category', [['PHYSICAL', 'Physical'], ['SPECIAL', 'Special'], ['STATUS', 'Status']], d.category, !!cap.category)));
        if (cap.type && !cap.category) fields.push(h('div', { class: 'faint', style: { fontSize: '13px' }, text: 'In this game a move is physical or special depending on its type.' }));
        // secondary effects
        const effects = [];
        if (cap.statusType || cap.statusChance) {
          effects.push(h('div', { class: 'grid two' },
            pick('Status it can cause', 'status', STATUSES, d.status === 'TOXIC_POISON' ? 'POISON' : d.status, !!cap.statusType),
            num('Chance of the status', 'statusChance', 0, 100, d.statusChance, !!cap.statusChance, (v) => v + '%')));
        }
        if (cap.flinchChance) effects.push(num('Chance to flinch', 'flinchChance', 0, 100, d.flinchChance, true, (v) => v + '%'));
        for (let n = 1; n <= Math.max(0, cap.statChangeSlots || 0); n++) {
          const sc = d.stats[n - 1] || { stat: 'NONE', stages: 0, chance: 0 };
          if (n > 1 && sc.stat === 'NONE' && !(('stat' + (n - 1)) in e.values) && (d.stats[n - 2] || {}).stat === 'NONE') continue;
          effects.push(h('div', { class: 'stack', style: { padding: '8px', border: '1px dashed var(--line)', borderRadius: '8px' } },
            h('div', { class: 'muted', text: 'Stat change ' + n + (d.userStats ? ' (on the user)' : ' (on the target, unless the move is a self boost)') }),
            h('div', { class: 'grid two' },
              pick('Stat', 'stat' + n, STATS, sc.stat, !!cap.statChangeStat),
              num('Stages (negative lowers)', 'stat' + n + 'Stages', -6, 6, sc.stages, !!cap.statChangeStages, (v) => (v > 0 ? '+' : '') + v)),
            num('Chance', 'stat' + n + 'Chance', 0, 100, sc.chance, !!cap.statChangeChance, (v) => v + '%')));
        }
        if (cap.recoil || cap.absorb) effects.push(h('div', { class: 'grid two' },
          num('Recoil (% of the damage dealt)', 'recoil', 0, 100, d.recoil, !!cap.recoil, (v) => v + '%'),
          num('Drain (% of the damage dealt)', 'absorb', 0, 100, d.absorb, !!cap.absorb, (v) => v + '%')));
        if (cap.critical) effects.push(h('div', null, h('label', { class: 'field', text: 'Critical hit rate' }),
          segControl([{ value: 'normal', label: 'Normal' }, { value: 'increased', label: 'High' }, { value: 'guaranteed', label: 'Always' }], val('crit', d.crit), (v) => { set('crit', v, d.crit); draw(); }, false)));
        if (cap.hitCount) effects.push(h('div', { class: 'grid two' },
          num('Fewest hits', 'minHits', 1, 15, Math.max(1, d.minHits), true), num('Most hits', 'maxHits', 1, 15, Math.max(1, d.maxHits), true)));
        return h('div', { class: 'stack', style: { padding: '12px', border: '1px solid var(--line)', borderRadius: '10px' } }, head, ...fields,
          effects.length ? h('div', { class: 'stack' }, ...effects) : null,
          cap.sharedChance ? h('div', { class: 'faint', style: { fontSize: '13px' }, text: 'In this game a move has a single chance shared by its secondary effect: changing one chance changes them all.' }) : null,
          cap.viaEffectIndex ? h('div', { class: 'faint', style: { fontSize: '13px' }, text: 'Older games store effects as fixed combinations. A combination the game does not have is skipped and listed in the run log.' }) : null);
      });
      box.replaceChildren(
        rows.length ? h('div', { class: 'stack' }, ...rows) : h('div', { class: 'muted', text: 'No move chosen.' }),
        h('div', { style: { marginTop: '10px' } }, h('button', { class: 'btn small', type: 'button', onclick: () => openPicker({ title: 'Modify a move', items: S.moves, label: (s) => s.name, sub: (s) => '#' + s.id, onPick: (s) => { if (!y.moveEdits.some((e) => e.move === s.id)) { y.moveEdits.push({ move: s.id, values: {} }); save(); draw(); } } }) }, icon('plus'), 'Modify a move')),
        h('div', { class: 'faint', style: { fontSize: '13px' }, text: 'The text the game shows for an edited move is rewritten in English and Spanish so it says what the move now does (other languages keep their original text). Power, accuracy and PP are also shown on the game\'s own move screen.' }));
    };
    draw();
    return h('div', { class: 'card stack' }, sectionHead('Move modifier', 'Pick a move and change anything it has. Only what this game can store is shown.'), box);
  })();

  const movePpCard = (() => {
    const box = h('div', { class: 'stack' });
    const draw = () => {
      box.replaceChildren(...[
        ['healingMovePp', 'Recovery move PP', 'Direct, delayed and conditional self-healing moves (including Rest). Draining attacks and team healing are excluded.'],
        ['boostingMovePp', 'Strong boosting move PP', 'Status moves that raise the user by at least two stat stages in total, plus Belly Drum and Acupressure.'],
        ['protectingMovePp', 'Protecting move PP', 'Blocking and guarding moves such as Protect, Detect, Endure, King\'s Shield, Spiky Shield, Baneful Bunker, Obstruct, Wide Guard, Quick Guard, Crafty Shield and Mat Block.'],
      ].map(([key, label, tip]) => {
        const enabled = h('input', { type: 'checkbox', 'aria-label': label });
        enabled.checked = y[key] > 0;
        enabled.addEventListener('change', () => { y[key] = enabled.checked ? 5 : 0; save(); draw(); });
        return h('div', { class: 'stack', style: { gap: '6px' } },
          h('div', { class: 'opt' },
            h('div', { class: 'name' }, h('span', { class: 't', text: label }), infoButton(tip, 'options/moves.html')),
            h('label', { class: 'switch' }, enabled, h('span', { class: 'track' }), h('span', { class: 'thumb' }))),
          slider({ min: 1, max: 63, step: 1, value: y[key] || 5, numberInput: true, disabled: !enabled.checked, onInput: v => { y[key] = v; save(); } }));
      }));
    };
    draw();
    return h('div', { class: 'card stack' }, sectionHead('Move group PP', 'Optional base PP values. Individual move PP edits take priority. PP Ups still work normally.'), box);
  })();

  // --- mega finale
  // Reworked (12/10/2026, web UI feedback round 3): the finale used to be ONE choice (off, gym leaders + league,
  // boss trainers, all trainers), so gym leaders + league + evil-team bosses could not be combined and there was
  // no way to start later in the game. Tiers are now independent switches that can be mixed, and "from level"
  // only affects trainers whose strongest Pokemon (after every other change) is at that level or higher, which
  // works for every tier (a gym leader, an evil-team boss, a rival) without needing a story order. The buttons
  // under it come from the game's own vanilla gym leaders, evil bosses and so on (/api/trainer-progress), so
  // "from the 3rd gym leader" is one click.
  const megaCard = (() => {
    const box = h('div', { class: 'stack' });
    const m = y.megaFinale;
    const TIERS = [
      ['gymLeaders', 'Gym leaders'], ['league', 'Elite Four and Champion'], ['evilBosses', 'Evil-team bosses'],
      ['otherBosses', 'Other bosses (rivals, strong admins)'], ['everyone', 'Every trainer'],
    ];
    // Fixed (13/10/2026, web UI feedback): the quick-pick buttons below used to show and set each boss's level as
    // read straight off the unmodified ROM, with a disclaimer that it was "approximate" when trainer level scaling
    // was on. The backend's own fromLevel check (MegaFinaleApplier) compares against the trainer's FINAL level, after
    // scaling, so the buttons apply the same single percentage (24/10/2026, global takes priority): round(level
    // * (1 + percent / 100)), clamped to 1-100) the trainer randomizer itself uses, so clicking "Gym 3" sets the real
    // post-scaling threshold instead of the vanilla one.
    const scale = (level, percent) => Math.min(100, Math.max(1, Math.round(level * (1 + percent / 100))));
    const scaledLevel = (level) => scale(level, globalLevelsOn() ? y.levelModifier : (S.values.trainersLevelModified ? S.values.trainersLevelModifier || 0 : 0));
    const draw = () => {
      const progress = S.progress || [];
      const on = megaAny(m);
      const normalLevel = f.normalMegaLevel > 0 ? scaledLevel(f.normalMegaLevel) : 0;
      const activeLevel = m.normalPoint ? normalLevel : m.fromLevel;
      const levelLbl = h('span', { class: 'faint', style: { fontSize: '13px' }, text: activeLevel ? 'Only trainers whose strongest Pokemon is level ' + activeLevel + ' or higher.' : 'From the start of the game.' });
      const bossButtons = h('div', { class: 'row wrap' }, h('span', { class: 'faint', style: { fontSize: '13px' }, text: 'Start from:' }),
        h('button', { class: 'chip' + (!m.normalPoint && m.fromLevel === 0 ? ' on' : ''), type: 'button', text: 'The start', onclick: () => { m.normalPoint = false; m.fromLevel = 0; save(); draw(); } }),
        normalLevel ? h('button', { class: 'chip' + (m.normalPoint ? ' on' : ''), type: 'button', text: 'Normal point (Lv ' + normalLevel + ')', onclick: () => { m.normalPoint = !m.normalPoint; save(); draw(); } }) : null,
        ...progress.filter((it) => it.tier === 'gym' || it.tier === 'league' || it.tier === 'boss').map((it) => {
          const lvl = scaledLevel(it.level);
          return h('button', { class: 'chip' + (!m.normalPoint && m.fromLevel === lvl ? ' on' : ''), type: 'button', title: it.name, 'data-no-i18n': true, text: it.name + ' (Lv ' + lvl + ')', onclick: () => { m.normalPoint = false; m.fromLevel = lvl; save(); draw(); } });
        }));
      const disableSwitch = h('input', { type: 'checkbox', 'aria-label': 'Disable Mega Evolutions for enemy trainers (rivals, gyms, bosses)' });
      disableSwitch.checked = !!y.disableEnemyMegas;
      disableSwitch.addEventListener('change', () => { y.disableEnemyMegas = disableSwitch.checked; save(); draw(); });
      const disableRow = h('div', { class: 'opt' },
        h('div', { class: 'name' }, h('span', { class: 't', text: 'Disable Mega Evolutions for enemy trainers (rivals, gyms, bosses)' }),
          infoButton('Strips all Mega Stones from enemy trainers and overrides Mega Finale so no opponent can Mega Evolve.')),
        h('label', { class: 'switch' }, disableSwitch, h('span', { class: 'track' }), h('span', { class: 'thumb' })));
      if (y.disableEnemyMegas) {
        box.replaceChildren(
          disableRow,
          h('div', { class: 'notice', text: 'Blocked because enemy Mega Evolutions are disabled. All Mega Stones are stripped from enemy trainers.' }));
        return;
      }
      box.replaceChildren(
        disableRow,
        h('div', { class: 'row wrap' }, ...TIERS.map(([k, label]) => h('button', { class: 'chip' + (m[k] ? ' on' : ''), type: 'button', text: label, onclick: () => { m[k] = !m[k]; save(); draw(); } }))),
        h('div', { class: 'muted', style: { fontSize: '14px' }, text: on
          ? 'The last Pokemon of each chosen trainer holds a mega stone, so the fight ends with a Mega Evolution. A trainer that already has a Mega is left alone. You can combine any tiers.'
          : 'Pick one or more groups of trainers. Their last Pokemon will hold a mega stone, so the fight ends with a Mega Evolution.' }),
        on ? h('div', { class: 'stack' },
          h('button', { class: 'chip' + (m.replace ? ' on' : ''), type: 'button', text: 'Replace a last Pokemon that has no Mega by one that has', onclick: () => { m.replace = !m.replace; save(); draw(); } }),
          h('div', null, h('label', { class: 'field', text: 'Only from this level onward (0 = from the start)' }),
            slider({ min: 0, max: 100, step: 1, value: activeLevel, disabled: !!m.normalPoint, format: (v) => String(v), numberInput: true, onInput: (v) => { m.normalPoint = false; m.fromLevel = v; save(); levelLbl.textContent = v ? 'Only trainers whose strongest Pokemon is level ' + v + ' or higher.' : 'From the start of the game.'; }, onCommit: () => draw() }),
            levelLbl),
          bossButtons,
          h('div', { class: 'faint', style: { fontSize: '13px' }, text: 'The level is the trainer\'s strongest Pokemon after all changes. Bosses are ordered from lowest to highest level. Normal point uses the usual player Mega-unlock level, adjusted by trainer and global level settings.' })) : null);
    };
    draw();
    S.refreshMegaLevel = draw;
    if (f.megas && !S.progress) {
      api('/api/trainer-progress').then((r) => { S.progress = r.items || []; draw(); }).catch(() => { S.progress = []; });
    }
    return h('div', { class: 'card stack' + (f.megas ? '' : ' card-disabled') }, sectionHead('Mega finale', 'The last Pokemon of chosen trainers holds a mega stone, so the fight ends with a Mega Evolution.', f.megas ? h('span', { class: 'pill ok', text: 'Available for this game' }) : h('span', { class: 'pill bad', text: 'Not for this game' })), f.megas ? box : h('div', { class: 'notice', text: 'This game has no Mega Evolutions for trainers to use.' }));
  })();

  // --- early player Mega access (separated card, 03/12/2026; milestone selector 13/12/2026)
  const earlyPlayerMegaCard = (() => {
    const earlySupport = f.earlyPlayerMega || { available: false, reason: 'This game has no verified early player Mega patch.' };
    const milestones = Array.isArray(f.earlyPlayerMegaMilestones) ? f.earlyPlayerMegaMilestones : [];
    const early = h('input', { type: 'checkbox', 'aria-label': 'Early player Mega access', disabled: !earlySupport.available });
    early.checked = !!y.earlyPlayerMega;
    let msRow = null;
    if (earlySupport.available && milestones.length > 1) {
      const currentMs = milestones.some((m) => m.id === y.earlyPlayerMegaMilestone) ? y.earlyPlayerMegaMilestone : milestones[0].id;
      const msSelect = h('select', { 'aria-label': 'Unlock point', disabled: !early.checked },
        ...milestones.map((m) => h('option', { value: m.id, text: m.label })));
      msSelect.value = currentMs;
      msSelect.addEventListener('change', () => { y.earlyPlayerMegaMilestone = msSelect.value; save(); });
      early.addEventListener('change', () => { msSelect.disabled = !early.checked; });
      msRow = h('div', { class: 'opt' },
        h('div', { class: 'name' }, h('span', { class: 't', text: 'Unlock point' }),
          infoButton('Choose when the player receives Mega Evolution access.')),
        msSelect);
    }
    early.addEventListener('change', () => { y.earlyPlayerMega = early.checked; save(); });
    return h('div', { class: 'card stack' + (earlySupport.available ? '' : ' card-disabled') },
      sectionHead('Early player Mega access', 'Unlock player Mega Evolution before its story point (Gen 6, Gen 7 and Boundless Black 2).', availabilityPill(earlySupport)),
      h('div', { class: 'opt' },
        h('div', { class: 'name' }, h('span', { class: 't', text: 'Allow player Mega Evolution before story unlock' }),
          infoButton('Patches the battle Mega Ring check so you can Mega Evolve as soon as a Pokemon holds its Mega Stone. Story flags and gifts are preserved.')),
        h('label', { class: 'switch' }, early, h('span', { class: 'track' }), h('span', { class: 'thumb' }))),
      msRow,
      h('div', { class: 'faint', style: { fontSize: '13px' }, text: earlySupport.available
        ? 'Independent of enemy Mega Finale settings. A matching Mega Stone is still required. Patches the game code (asks for confirmation before saving).'
        : earlySupport.reason }));
  })();

  // --- incremental difficulty (15/12/2026)
  const incrementalDifficultyCard = (() => {
    const box = h('div', { class: 'stack' });
    const MODES = [
      { value: 'off', label: 'Off' },
      { value: 'gentle', label: 'Gentle' },
      { value: 'standard', label: 'Balanced' },
      { value: 'hard', label: 'Challenging' },
      { value: 'custom', label: 'Custom' },
    ];
    const SCOPES = [
      ['incrementalDifficultyWild', 'Wild Pokemon'],
      ['incrementalDifficultyRegularTrainers', 'Regular trainers'],
      ['incrementalDifficultyBossTrainers', 'Boss & important trainers'],
      ['incrementalDifficultyStatic', 'Static & gift Pokemon'],
    ];
    const PRESET_BANDS = {
      gentle: [
        { maxLevel: 12, minBst: 0, maxBst: 370, legendaries: 'none' },
        { maxLevel: 22, minBst: 0, maxBst: 440, legendaries: 'none' },
        { maxLevel: 34, minBst: 0, maxBst: 510, legendaries: 'none' },
        { maxLevel: 44, minBst: 0, maxBst: 570, legendaries: 'no_strong' },
        { maxLevel: 100, minBst: 0, maxBst: 9999, legendaries: 'all' },
      ],
      standard: [
        { maxLevel: 12, minBst: 0, maxBst: 420, legendaries: 'none' },
        { maxLevel: 22, minBst: 0, maxBst: 490, legendaries: 'none' },
        { maxLevel: 32, minBst: 0, maxBst: 555, legendaries: 'none' },
        { maxLevel: 42, minBst: 0, maxBst: 610, legendaries: 'no_strong' },
        { maxLevel: 100, minBst: 0, maxBst: 9999, legendaries: 'all' },
      ],
      hard: [
        { maxLevel: 10, minBst: 280, maxBst: 460, legendaries: 'none' },
        { maxLevel: 20, minBst: 350, maxBst: 525, legendaries: 'none' },
        { maxLevel: 30, minBst: 420, maxBst: 585, legendaries: 'no_strong' },
        { maxLevel: 42, minBst: 470, maxBst: 630, legendaries: 'no_strong' },
        { maxLevel: 100, minBst: 500, maxBst: 9999, legendaries: 'all' },
      ],
    };
    const cloneBandsScaled = (arr) => arr.map((b) => ({ maxLevel: b.maxLevel >= 100 ? 100 : scaleLevelGlobal(b.maxLevel), minBst: b.minBst, maxBst: b.maxBst, legendaries: b.legendaries }));
    const ensureBands = () => {
      if (!Array.isArray(y.incrementalDifficultyBands) || !y.incrementalDifficultyBands.length) {
        y.incrementalDifficultyBands = cloneBandsScaled(PRESET_BANDS.standard);
      }
      return y.incrementalDifficultyBands;
    };
    const LEG_LABELS = { none: 'Blocked', no_strong: 'No strong', all: 'All' };
    const GYM_STAGE_NAMES = ['1st Gym', '2nd Gym', '3rd Gym', '4th Gym', 'After 4th Gym'];
    const renderStageSummary = (bands, isPreset) => {
      const rows = bands.map((b, idx) => {
        const sLv = isPreset ? scaleLevelGlobal(b.maxLevel) : b.maxLevel;
        const stageLbl = isPreset
          ? (idx < 4 ? (GYM_STAGE_NAMES[idx] + ' (up to Lv ' + sLv + ')') : ('After 4th Gym (Lv ' + (scaleLevelGlobal(bands[3].maxLevel) + 1) + '+)'))
          : (b.maxLevel >= 100 ? ('Final stage (up to Lv 100)') : ('Up to Lv ' + sLv + ' (' + gymContextLabel(sLv) + ')'));
        const bstStr = b.maxBst >= 9999
          ? (b.minBst > 0 ? (b.minBst + '+ uncapped') : 'Uncapped')
          : ((b.minBst > 0 ? b.minBst : 0) + '–' + b.maxBst + ' BST');
        const exMin = b.minBst > 0 ? ('Min: ' + bstExampleFor(b.minBst)) : 'Min: Any';
        const exMax = b.maxBst >= 9999 ? 'Max: Any (Dragonite / Mewtwo)' : ('Max: ' + bstExampleFor(b.maxBst));
        return h('div', { class: 'stage-row', 'data-no-i18n': true },
          h('strong', { style: { color: 'var(--text)' }, text: stageLbl }),
          h('span', { style: { color: 'var(--cyan)', fontFamily: 'var(--mono)' }, text: bstStr }),
          h('span', { class: 'faint', text: LEG_LABELS[b.legendaries] || 'Blocked' }),
          h('span', { class: 'muted', style: { fontSize: '12px' }, text: exMin + ' · ' + exMax }));
      });
      return h('div', { class: 'stage-table' },
        h('div', { class: 'stage-row hdr' },
          h('span', { text: 'Stage' }),
          h('span', { text: 'BST Range' }),
          h('span', { text: 'Legendaries' }),
          h('span', { text: 'Examples (Min / Max)' })),
        ...rows);
    };
    const draw = () => {
      const mode = y.incrementalDifficulty || 'off';
      const nodes = [
        segControl(MODES, mode, (v) => {
          y.incrementalDifficulty = v;
          if (v === 'custom') ensureBands();
          save();
          draw();
        }, false),
      ];
      if (mode === 'off') {
        nodes.push(h('div', { class: 'muted', style: { fontSize: '13.5px' }, text: 'Off: Pokemon strength is not gated by route or trainer level.' }));
      } else if (mode !== 'custom') {
        nodes.push(renderStageSummary(PRESET_BANDS[mode] || PRESET_BANDS.standard, true));
      }
      if (mode === 'custom') {
        const bands = ensureBands();
        const headerRow = h('div', {
          style: { display: 'grid', gridTemplateColumns: '84px 92px 104px 1fr 32px', gap: '8px', alignItems: 'center', fontSize: '12px', fontWeight: '600', color: 'var(--muted)' }
        },
          h('span', { text: 'Up to Lv' }),
          h('span', { text: 'Min BST' }),
          h('span', { text: 'Max BST' }),
          h('span', { text: 'Legendaries' }),
          h('span', { text: '' }),
        );
        const rows = bands.map((b, idx) => {
          const lvlIn = h('input', {
            type: 'number', min: 1, max: 100, value: b.maxLevel,
            style: { width: '100%', padding: '6px 8px' },
            onchange: (e) => {
              b.maxLevel = Math.max(1, Math.min(100, parseInt(e.target.value, 10) || b.maxLevel));
              bands.sort((a, c) => a.maxLevel - c.maxLevel);
              save();
              draw();
            },
          });
          const minIn = h('input', {
            type: 'number', min: 0, max: 999, step: 5, value: b.minBst,
            style: { width: '100%', padding: '6px 8px' },
            onchange: (e) => {
              b.minBst = Math.max(0, Math.min(999, parseInt(e.target.value, 10) || 0));
              if (b.maxBst > 0 && b.maxBst < 9999 && b.maxBst < b.minBst) b.maxBst = b.minBst;
              save();
              draw();
            },
          });
          const maxIn = h('input', {
            type: 'number', min: 0, max: 9999, step: 5,
            value: (b.maxBst > 0 && b.maxBst < 9999) ? b.maxBst : '',
            placeholder: 'Uncapped',
            style: { width: '100%', padding: '6px 8px' },
            onchange: (e) => {
              const raw = String(e.target.value || '').trim();
              if (!raw) { b.maxBst = 9999; }
              else {
                const n = parseInt(raw, 10);
                b.maxBst = (!n || n <= 0 || n >= 9999) ? 9999 : Math.max(b.minBst, n);
              }
              save();
              draw();
            },
          });
          const legSel = h('select', {
            style: { width: '100%', padding: '6px 8px' },
            onchange: (e) => { b.legendaries = e.target.value; save(); draw(); },
          },
            h('option', { value: 'none', text: 'Blocked' }),
            h('option', { value: 'no_strong', text: 'No strong' }),
            h('option', { value: 'all', text: 'All' }),
          );
          legSel.value = b.legendaries || 'none';
          const rmBtn = h('button', {
            type: 'button', class: 'btn', text: '×',
            disabled: bands.length <= 1,
            style: { padding: '4px 0', width: '32px', textAlign: 'center' },
            onclick: () => { if (bands.length > 1) { bands.splice(idx, 1); save(); draw(); } },
          });
          return h('div', {
            style: { display: 'grid', gridTemplateColumns: '84px 92px 104px 1fr 32px', gap: '8px', alignItems: 'center' }
          }, lvlIn, minIn, maxIn, legSel, rmBtn);
        });
        const controlsRow = h('div', { class: 'row wrap', style: { gap: '6px', alignItems: 'center' } },
          h('span', { class: 'muted', style: { fontSize: '12.5px' }, text: 'Start from preset:' }),
          h('button', { type: 'button', class: 'chip', text: 'Gentle', onclick: () => { y.incrementalDifficultyBands = cloneBandsScaled(PRESET_BANDS.gentle); save(); draw(); } }),
          h('button', { type: 'button', class: 'chip', text: 'Balanced', onclick: () => { y.incrementalDifficultyBands = cloneBandsScaled(PRESET_BANDS.standard); save(); draw(); } }),
          h('button', { type: 'button', class: 'chip', text: 'Challenging', onclick: () => { y.incrementalDifficultyBands = cloneBandsScaled(PRESET_BANDS.hard); save(); draw(); } }),
          h('button', {
            type: 'button', class: 'btn', text: '+ Add level band',
            disabled: bands.length >= 8,
            style: { marginLeft: 'auto', padding: '5px 10px', fontSize: '12.5px' },
            onclick: () => {
              if (bands.length >= 8) return;
              const prev = bands[bands.length - 1];
              const newLvl = prev.maxLevel < 100 ? Math.min(100, prev.maxLevel + 10) : Math.max(1, prev.maxLevel - 10);
              bands.push({ maxLevel: newLvl, minBst: prev.minBst, maxBst: prev.maxBst, legendaries: prev.legendaries });
              bands.sort((a, c) => a.maxLevel - c.maxLevel);
              save();
              draw();
            },
          }),
        );
        nodes.push(
          h('div', { class: 'stack', style: { gap: '8px', padding: '10px 12px', border: '1px solid var(--border)', borderRadius: '10px', background: 'var(--bg-soft, rgba(255,255,255,0.02))' } },
            controlsRow,
            headerRow,
            ...rows,
            h('div', { class: 'muted', style: { fontSize: '12px' }, text: 'Leave Max BST empty for uncapped. Bands are matched from lowest level upward.' }),
          ),
          renderStageSummary(bands, false)
        );
      }
      if (mode !== 'off') {
        nodes.push(
          h('div', { class: 'stack', style: { gap: '6px' } },
            h('label', { class: 'field', text: 'Apply incremental progression to' }),
            h('div', { class: 'row wrap' }, ...SCOPES.map(([k, label]) =>
              h('button', { class: 'chip' + (y[k] ? ' on' : ''), type: 'button', text: label, onclick: () => { y[k] = !y[k]; save(); draw(); } }))))
        );
      }
      box.replaceChildren(...nodes);
    };
    draw();
    return h('div', { class: 'card stack' },
      sectionHead('Make difficulty incremental', 'Scale Pokemon strength smoothly by level so early routes never roll Legendaries or high-BST single-stage monsters.'),
      box);
  })();

  // --- difficulty quick presets (03/12/2026)
  const difficultyPresetCard = (() => {
    const applyDiff = (label, vals, yaoPatch) => {
      for (const [k, v] of Object.entries(vals)) if (k in S.defaults) S.values[k] = v;
      Object.assign(S.yao, yaoPatch);
      save();
      renderRandomizerContent();
      toast('Difficulty preset applied: ' + label, 'ok');
    };
    const presets = [
      ['Easy', 'Lower trainer levels (-10%), standard movesets, no extra trainer Pokemon.', {
        trainersLevelModified: true, trainersLevelModifier: -10, trainersEvolveTheirPokemon: false,
        additionalBossTrainerPokemon: 0, additionalImportantTrainerPokemon: 0, additionalRegularTrainerPokemon: 0,
        betterBossTrainerMovesets: false, betterImportantTrainerMovesets: false, betterRegularTrainerMovesets: false,
        randomizeHeldItemsForBossTrainerPokemon: false, randomizeHeldItemsForImportantTrainerPokemon: false, randomizeHeldItemsForRegularTrainerPokemon: false,
      }, { incrementalMovesets: true, movesetsMatchStats: true, movesetsDropWeakLate: true, movesetsAllowStatus: true, trainerItems: 'tiered' }],
      ['Regular', 'Vanilla levels, tuned movesets for all trainers (with early power ceiling), balanced gauntlet cap.', {
        trainersLevelModified: false, trainersLevelModifier: 0, trainersEvolveTheirPokemon: false,
        additionalBossTrainerPokemon: 0, additionalImportantTrainerPokemon: 0, additionalRegularTrainerPokemon: 0,
        betterBossTrainerMovesets: true, betterImportantTrainerMovesets: true, betterRegularTrainerMovesets: true,
        randomizeHeldItemsForBossTrainerPokemon: false, randomizeHeldItemsForImportantTrainerPokemon: false, randomizeHeldItemsForRegularTrainerPokemon: false,
      }, { incrementalMovesets: true, movesetsMatchStats: true, movesetsDropWeakLate: true, movesetsAllowStatus: true, trainerItems: 'tiered', gauntletMode: 'cap', gauntletCap: 3 }],
      ['Hard', 'Trainers +10% levels, evolved teams, +1 boss Pokemon, tuned movesets for all trainers and sensible held items.', {
        trainersLevelModified: true, trainersLevelModifier: 10, trainersEvolveTheirPokemon: true,
        additionalBossTrainerPokemon: 1, additionalImportantTrainerPokemon: 1, additionalRegularTrainerPokemon: 0,
        betterBossTrainerMovesets: true, betterImportantTrainerMovesets: true, betterRegularTrainerMovesets: true,
        randomizeHeldItemsForBossTrainerPokemon: true, randomizeHeldItemsForImportantTrainerPokemon: true, randomizeHeldItemsForRegularTrainerPokemon: false,
        sensibleItemsOnlyForTrainerPokemon: true,
      }, { incrementalMovesets: true, movesetsMatchStats: true, movesetsDropWeakLate: true, movesetsAllowStatus: true, trainerItems: 'tiered', gauntletMode: 'cap', gauntletCap: 3 }],
      ['Challenge', 'Trainers +20% levels, evolved teams, +2 boss / +1 important Pokemon, better movesets & held items for everyone, strict level caps.', {
        trainersLevelModified: true, trainersLevelModifier: 20, trainersEvolveTheirPokemon: true,
        additionalBossTrainerPokemon: 2, additionalImportantTrainerPokemon: 1, additionalRegularTrainerPokemon: 0,
        betterBossTrainerMovesets: true, betterImportantTrainerMovesets: true, betterRegularTrainerMovesets: true,
        randomizeHeldItemsForBossTrainerPokemon: true, randomizeHeldItemsForImportantTrainerPokemon: true, randomizeHeldItemsForRegularTrainerPokemon: true,
        sensibleItemsOnlyForTrainerPokemon: true, diverseTypesForBossTrainers: true,
      }, { incrementalMovesets: true, movesetsMatchStats: true, movesetsDropWeakLate: true, movesetsAllowStatus: true, trainerItems: 'tiered', hardLevelCaps: !!(f.hardLevelCaps && f.hardLevelCaps.available), gauntletMode: 'cap', gauntletCap: 4 }],
      ['Completely Random', 'No incremental power curve or stat filtering: trainers get wild, unpredictable movesets and random held items.', {
        trainersLevelModified: false, trainersLevelModifier: 0,
        betterBossTrainerMovesets: true, betterImportantTrainerMovesets: true, betterRegularTrainerMovesets: true,
        randomizeHeldItemsForBossTrainerPokemon: true, randomizeHeldItemsForImportantTrainerPokemon: true, randomizeHeldItemsForRegularTrainerPokemon: true,
        sensibleItemsOnlyForTrainerPokemon: false,
      }, { incrementalMovesets: false, movesetsMatchStats: false, movesetsDropWeakLate: false, movesetsAllowStatus: true, trainerItems: 'unchanged' }],
    ];
    return h('div', { class: 'card stack' },
      sectionHead('Difficulty presets', 'One-click starting points for trainer difficulty. You can still fine-tune any setting below.'),
      h('div', { class: 'row wrap', style: { gap: '8px' } }, ...presets.map(([label, tip, vals, yp]) =>
        h('button', { class: 'chip', type: 'button', title: tip, text: label, onclick: () => applyDiff(label, vals, yp) }))));
  })();

  // --- battle style rules
  // Added (13/10/2026, web UI feedback item 49): the battle items a trainer's AI uses (Potion, Full Restore...), which
  // the original randomizer never touched, so an ordinary trainer on an early route could heal with a Full Restore.
  const itemsCard = (() => {
    const box = h('div', { class: 'stack' });
    const draw = () => {
      const tiered = y.trainerItems !== 'unchanged';
      box.replaceChildren(
        segControl([{ value: 'tiered', label: 'Limit by tier and stage' }, { value: 'unchanged', label: 'Keep the game\'s own' }], y.trainerItems, (v) => { y.trainerItems = v; save(); draw(); }, false),
        h('div', { class: 'muted', style: { fontSize: '14px' }, text: tiered ? 'Items trainers use during a battle are limited so early fights stay fair. Items are only ever lowered or removed, never added.' : 'Trainers keep whatever the game gave them.' }),
        tiered ? h('div', { class: 'stack', style: { gap: '6px' } },
          h('div', { class: 'faint', style: { fontSize: '13px' }, text: 'Ordinary trainers: no items (unless you allow Potions below). Gym leaders: only the potion that fits the stage of the game, Potion before level 20, Super Potion before 35, Hyper Potion before 50, then Max Potion, and never Full Restore. Elite Four and Champion: Full Restore from level 35. Evil-team bosses, rivals and other bosses: Full Restore from level 45, potions before that. Full Heal and X items only for bosses from level 30 (gym leaders from 40). Revives are removed for everybody. The stage is the highest level in the trainer\'s team.' }),
          (() => { const i = h('input', { type: 'checkbox', 'aria-label': 'Ordinary trainers keep Potions' }); i.checked = !!y.regularTrainersKeepItems; i.addEventListener('change', () => { y.regularTrainersKeepItems = i.checked; save(); });
            return h('div', { class: 'opt' }, h('div', { class: 'name' }, h('span', { class: 't', text: 'Ordinary trainers may keep Potion and Super Potion' }), infoButton('Off by default: ordinary trainers use no items at all. On: they keep a Potion or Super Potion (never more, and cheap status cures), so long routes are a little less predictable.')), h('label', { class: 'switch' }, i, h('span', { class: 'track' }), h('span', { class: 'thumb' }))); })()) : null);
    };
    draw();
    const avail = f.trainerItems !== false;
    return h('div', { class: 'card stack' + (avail ? '' : ' card-disabled') },
      sectionHead('Trainer battle items', 'The Potions, Full Restores and other items trainers use mid-battle.', avail ? null : h('span', { class: 'pill warn', text: 'Not for this game' })),
      avail ? box : h('div', { class: 'notice', text: 'This game does not store battle items for trainers in a way the program can change (Gen 1 and 2), so nothing is changed.' }));
  })();

  // Added (12/10/2026, web UI feedback round 3): the native "Trainer battle style" only applies one style to every
  // trainer. These rules say, for a group of trainers, "this percent of them fight as a double battle (or
  // triple / rotation)", for example 10% of gym leaders and bosses. They run after the native setting.
  const battleRulesCard = (() => {
    const box = h('div', { class: 'stack' });
    const styles = f.battleStyles || [];
    const available = styles.length > 0;
    const STYLE_LABEL = { DOUBLE: 'Double battle', TRIPLE: 'Triple battle', ROTATION: 'Rotation battle' };
    const GROUPS = [['gymLeaders', 'Gym leaders'], ['league', 'Elite Four and Champion'], ['evilBosses', 'Evil-team bosses'], ['otherBosses', 'Other bosses (rivals, strong admins)'], ['everyone', 'Every trainer (all, including bosses)']];
    const draw = () => {
      const rules = y.battleStyleRules;
      const rows = rules.map((r, i) => {
        const gsel = h('select', { 'aria-label': 'Trainer group' }, GROUPS.map(([v, l]) => h('option', { value: v, text: l })));
        gsel.value = r.group; gsel.addEventListener('change', () => { r.group = gsel.value; save(); draw(); });
        const ssel = h('select', { 'aria-label': 'Battle style' }, styles.map((v) => h('option', { value: v, text: STYLE_LABEL[v] || v })));
        ssel.value = styles.includes(r.style) ? r.style : styles[0]; if (r.style !== ssel.value) { r.style = ssel.value; save(); }
        ssel.addEventListener('change', () => { r.style = ssel.value; save(); draw(); });
        const sentence = h('div', { class: 'faint', style: { fontSize: '13px' }, text: r.chance + '% of ' + (GROUPS.find((g) => g[0] === r.group) || ['', r.group])[1].toLowerCase() + ' fight as a ' + (STYLE_LABEL[r.style] || r.style).toLowerCase() + '.' });
        return h('div', { class: 'stack', style: { padding: '12px', border: '1px solid var(--line)', borderRadius: '10px' } },
          h('div', { class: 'row spread wrap' }, h('div', { class: 'row wrap' }, gsel, ssel), h('button', { class: 'icon-btn', type: 'button', 'aria-label': 'Remove', onclick: () => { rules.splice(i, 1); save(); draw(); } }, icon('x'))),
          h('label', { class: 'field', text: 'Chance for each trainer in the group (%)' }),
          slider({ min: 1, max: 100, step: 1, value: r.chance, format: (v) => v + '%', numberInput: true, onInput: (v) => { r.chance = v; save(); sentence.textContent = v + '% of ' + (GROUPS.find((g) => g[0] === r.group) || ['', r.group])[1].toLowerCase() + ' fight as a ' + (STYLE_LABEL[r.style] || r.style).toLowerCase() + '.'; } }),
          sentence);
      });
      box.replaceChildren(
        rows.length ? h('div', { class: 'stack' }, ...rows) : h('div', { class: 'muted', text: 'No rules. Add one, for example "10% of gym leaders fight as a double battle".' }),
        h('div', null, h('button', { class: 'btn small', type: 'button', disabled: rules.length >= 8, onclick: () => { rules.push({ group: 'gymLeaders', style: styles[0], chance: 10 }); save(); draw(); } }, icon('plus'), 'Add a rule')),
        h('div', { class: 'faint', style: { fontSize: '13px' }, text: 'Rules run after "Trainer battle style" above. Each trainer is checked against the rules from top to bottom, and the first rule that matches and succeeds decides its style. The chance is per trainer: 10% means each individual trainer in the group has a 10% chance of fighting as a double, so a gym with 5 trainers has roughly a 41% chance of containing at least one double. "Every trainer" matches all trainers in the game, including bosses. A double battle with a one-Pokemon team repeats that Pokemon. Not available in Gen 1 and 2.' }));
    };
    draw();
    return h('div', { class: 'card stack' + (available ? '' : ' card-disabled') }, sectionHead('Battle style chances', 'Make some trainers fight as double (or triple, rotation) battles by chance.', available ? h('span', { class: 'pill ok', text: 'Available for this game' }) : h('span', { class: 'pill bad', text: 'Not for this game' })), available ? box : h('div', { class: 'notice', text: 'This game has no battle styles other than single battles.' }));
  })();

  // --- player sprites
  // Built but intentionally left out of the returned object below (11/10/2026, web UI feedback item 10):
  // hidden from the web UI for the v1.0.0 release. See the comment next to the return statement.
  const spriteCard = (() => {
    const box = h('div', { class: 'stack' });
    const sp = y.playerSprites;
    const field = (label, key) => {
      const input = h('input', { type: 'text', value: sp[key], placeholder: 'Path of a sprite sheet (PNG)', 'aria-label': label, oninput: (e) => { sp[key] = e.target.value; save(); } });
      return h('div', null, h('label', { class: 'field', text: label }), h('div', { class: 'row' }, input, h('button', { class: 'btn', type: 'button', onclick: () => nativeBrowse({ mode: 'open', filter: 'png', startDir: (sp[key] || S.rom.path).replace(/[\\/][^\\/]*$/, ''), title: 'Choose a sprite sheet (PNG)', onPick: (p) => { sp[key] = p; input.value = p; showPathEnd(input); save(); } }) }, icon('folder'), 'Browse')));
    };
    const draw = () => {
      box.replaceChildren(
        h('div', { class: 'muted', style: { fontSize: '14px' }, text: 'Replace the walking sprites of the player. Export the game\'s own sheets as templates, draw over them, and choose the PNG files here. 8 frames per row, 32 by 32 pixels each, at most 15 colours plus transparency.' }),
        field('Boy sheet', 'male'), field('Girl sheet', 'female'),
        h('div', { class: 'row wrap' }, h('button', { class: 'btn', type: 'button', onclick: () => nativeBrowse({ mode: 'save', startDir: S.rom.path.replace(/[\\/][^\\/]*$/, ''), title: 'Folder for the template sheets (type any file name)', onPick: async (p) => {
          const folder = p.replace(/[\\/][^\\/]*$/, '');
          try { const r = await api('/api/player-sprites/export', { folder }); toast('Templates written to ' + folder + ' (player-boy.png and player-girl.png).', 'ok', 8000); } catch (e) { toast(e.message, 'bad', 9000); }
        } }) }, icon('folder'), 'Export the templates'), h('span', { class: 'faint', style: { fontSize: '12.5px' }, text: 'The templates are the game\'s own artwork: keep them to yourself.' })));
    };
    draw();
    return h('div', { class: 'card stack' + (f.playerSprites.available ? '' : ' card-disabled') }, sectionHead('Player sprites', 'Your own character in the overworld.', availabilityPill(f.playerSprites)), f.playerSprites.available ? box : reasonNotice('Player sprites are unavailable for this game.', f.playerSprites.reason));
  })();

  // --- booster
  // Rewritten for clarity (11/10/2026, style polish item 4.2): the floor used to be a bare number with no
  // visible effect, and each chosen Pokemon showed only a percentage. The floor's label and note now say
  // exactly what it does to a Pokemon's six stats, and every chosen-Pokemon row shows a real
  // "current base stat total -> new base stat total" preview, the same before/after treatment the per-species
  // stat editor (built earlier today) already uses, instead of a bare percentage with no visible outcome.
  // The floor itself is also now restricted to fully evolved Pokemon (BoosterApplier.java, same date): a
  // starter or baby Pokemon only gets stronger by evolving, not by this automatic rule, which the note below
  // and the "off" case both explain.
  // Merged (11/10/2026, web UI feedback item 25): this card used to also have a "Boost chosen Pokemon" picker
  // (species + percent, raise only). That picker was a strict subset of the per-species stat editor's quick mode
  // below (same idea, but quick mode can also lower stats), so the project owner had them merged into one. This
  // card now only holds the automatic floor; to raise or lower one chosen Pokemon's stats, use the stat editor.
  // Reworked (12/10/2026, web UI feedback round 3): the floor used to be a bare slider where "off" meant
  // "dragged all the way back to 0", with no quick way to switch it off and no way to type an exact total. It now
  // has its own on/off switch (the last chosen total is remembered while it is off, so switching it back on does
  // not start from scratch), an exact number field next to the slider, quick-pick totals, and a live preview
  // computed from this game's own Pokemon (how many fully evolved Pokemon are below the chosen total and how many
  // points they gain on average) so the effect is visible before running.
  const boostCard = (() => {
    const box = h('div', { class: 'stack' });
    const FLOOR_MAX = 780;
    const draw = () => {
      const on = y.boostFloor > 0;
      if (on) S.floorMemory = y.boostFloor;
      const sw = (() => {
        const i = h('input', { type: 'checkbox', 'aria-label': 'Automatic stat floor' }); i.checked = on;
        i.addEventListener('change', () => { y.boostFloor = i.checked ? (S.floorMemory || 450) : 0; save(); draw(); });
        return h('label', { class: 'switch' }, i, h('span', { class: 'track' }), h('span', { class: 'thumb' }));
      })();
      const parts = [h('div', { class: 'opt' }, h('div', { class: 'name' }, h('span', { class: 't', text: 'Boost weak, fully evolved Pokemon' }),
        infoButton('Every Pokemon with nothing left to evolve into and a base stat total below the number you choose counts as weak. You pick how they are boosted: up to that total, or by a percentage of their own total. The extra points are spread over its six stats in the proportions it already has (a fast Pokemon stays fast), no stat is ever lowered, and each stat stays within the game\'s own limit.')), sw)];
      if (on) {
        const impact = h('div', { class: 'faint', style: { fontSize: '13px' } });
        const refreshImpact = () => {
          const finals = S.species.filter((p) => !p.form && p.bs && p.final !== false);
          const sum = (p) => p.bs.hp + p.bs.attack + p.bs.defense + p.bs.spatk + p.bs.spdef + p.bs.speed;
          const weak = finals.filter((p) => sum(p) < y.boostFloor);
          if (!finals.length) { impact.textContent = ''; return; }
          if (!weak.length) { impact.textContent = 'No fully evolved Pokemon in this game is below ' + y.boostFloor + ', so this would change nothing. Choose a higher total.'; return; }
          const before = weak.map(sum);
          const next = weak.map((b) => (y.boostPercent > 0 ? Math.min(1530, Math.round(sum(b) * (1 + y.boostPercent / 100))) : y.boostFloor));
          const avg = (a) => Math.round(a.reduce((x, c) => x + c, 0) / a.length);
          const weakest = weak.reduce((a, b) => (sum(a) < sum(b) ? a : b));
          const strongest = weak.reduce((a, b) => (sum(a) > sum(b) ? a : b));
          const wNext = y.boostPercent > 0 ? Math.min(1530, Math.round(sum(weakest) * (1 + y.boostPercent / 100))) : y.boostFloor;
          const sNext = y.boostPercent > 0 ? Math.min(1530, Math.round(sum(strongest) * (1 + y.boostPercent / 100))) : y.boostFloor;
          impact.textContent = 'In this game, ' + weak.length + ' of ' + finals.length + ' fully evolved Pokemon are below ' + y.boostFloor + ' and count as weak. Their average total goes from ' + avg(before) + ' to about ' + avg(next) + ' (weakest: ' + weakest.name + ' ' + sum(weakest) + ' to about ' + wNext + '; strongest of them: ' + strongest.name + ' ' + sum(strongest) + ' to about ' + sNext + '). Pokemon that still have an evolution ahead of them, and Pokemon at or above ' + y.boostFloor + ', are never touched. No stat goes above the game\'s limit.';
        };
        const pct = y.boostPercent > 0;
        const pctControls = pct ? h('div', { class: 'stack', style: { gap: '8px' } },
          h('label', { class: 'field', text: 'Boost each weak Pokemon by (drag, or type an exact number)' }),
          slider({ min: 1, max: 100, step: 1, value: y.boostPercent, format: (v) => v + '%', numberInput: true, onInput: (v) => { y.boostPercent = v; S.percentMemory = v; save(); refreshImpact(); } }),
          h('div', { class: 'row wrap' }, h('span', { class: 'faint', style: { fontSize: '13px' }, text: 'Quick picks:' }),
            ...[10, 20, 30, 50].map((n) => h('button', { class: 'chip' + (y.boostPercent === n ? ' on' : ''), type: 'button', text: n + '%', onclick: () => { y.boostPercent = n; S.percentMemory = n; save(); draw(); } })))) : null;
        refreshImpact();
        parts.push(
          h('label', { class: 'field', text: 'A fully evolved Pokemon is weak when its base stat total is below (drag, or type an exact number)' }),
          slider({ min: 100, max: FLOOR_MAX, step: 5, value: y.boostFloor, format: (v) => String(v), numberInput: true, onInput: (v) => { y.boostFloor = v; S.floorMemory = v; save(); refreshImpact(); } }),
          h('div', { class: 'row wrap' }, h('span', { class: 'faint', style: { fontSize: '13px' }, text: 'Quick picks:' }),
            ...[400, 450, 500, 550, 600].map((n) => h('button', { class: 'chip' + (y.boostFloor === n ? ' on' : ''), type: 'button', text: String(n), onclick: () => { y.boostFloor = n; S.floorMemory = n; save(); draw(); } }))),
          h('label', { class: 'field', text: 'How much are they boosted?' }),
          segControl([{ value: 'floor', label: 'Up to that total' }, { value: 'percent', label: 'By a percentage' }], pct ? 'percent' : 'floor', (v) => { y.boostPercent = v === 'percent' ? (S.percentMemory || 20) : 0; save(); draw(); }, false),
          pctControls,
          impact);
      } else {
        parts.push(h('div', { class: 'faint', style: { fontSize: '13px' }, text: 'Off: no Pokemon is touched by this automatic rule. To raise or lower one chosen Pokemon\'s stats, use the per-Pokemon stat editor below.' }));
      }
      box.replaceChildren(...parts);
    };
    draw();
    return h('div', { class: 'card stack' }, sectionHead('Automatic stat boost', 'Boost the weak, fully evolved Pokemon in bulk: raise them to a minimum total, or by a percentage you choose. To boost one chosen Pokemon instead, use the per-Pokemon stat editor below.'), box);
  })();

  // --- per-species stat editor
  // Added (11/10/2026, upstream options review item 6 / web UI feedback item 9): quick mode is THE way to raise
  // or lower one chosen Pokemon's base stats by a percentage (it absorbed the old whole-dex "Boost chosen
  // Pokemon" picker, see web UI feedback item 25: that picker could only raise stats, quick mode can also lower
  // them, so the two were merged here). Fine-tune mode sets each of the six base stats independently, bounded to
  // the real minimum and maximum any Pokemon in this game has for that stat (f.statBounds, computed server side
  // from the loaded game's own species data, never a guessed range).
  const STAT_KEYS = [
    { key: 'hp', label: 'HP' }, { key: 'attack', label: 'Attack' }, { key: 'defense', label: 'Defense' },
    { key: 'spatk', label: 'Sp. Atk' }, { key: 'spdef', label: 'Sp. Def' }, { key: 'speed', label: 'Speed' },
  ];
  const statEditCard = (() => {
    const box = h('div', { class: 'stack' });
    const bounds = f.statBounds || Object.fromEntries(STAT_KEYS.map((k) => [k.key, { min: 0, max: 255 }]));
    const currentStats = (n) => (S.species.find((s) => s.n === n) || {}).bs || { hp: 50, attack: 50, defense: 50, spatk: 50, spdef: 50, speed: 50 };
    const gameTypes = f.types || [];
    const typeLabel = (t) => t.charAt(0) + t.slice(1).toLowerCase();
    const speciesOf = (n) => S.species.find((s) => s.n === n) || {};
    // Pokemon modifier (15/10/2026, v1.1.0): the same row now also changes the types of the Pokemon, for example
    // Milotic as Water and Fairy. An empty choice leaves that type as the game has it.
    const typeSelect = (value, current, allowNone, onPick) => {
      const sel = h('select', { 'aria-label': 'Type', style: { maxWidth: '190px' } },
        h('option', { value: '', text: current ? 'Keep (' + typeLabel(current) + ')' : 'Keep (none)' }),
        allowNone ? h('option', { value: 'NONE', text: 'No second type' }) : null,
        ...gameTypes.map((t) => h('option', { value: t, text: typeLabel(t) })));
      sel.value = value || '';
      sel.addEventListener('change', () => onPick(sel.value));
      return sel;
    };
    const draw = () => {
      const rows = y.statEdits.map((e, i) => {
        const sp = speciesOf(e.species);
        const modeRow = h('div', { class: 'row spread wrap' }, speciesButton(e.species, (n) => { e.species = n; save(); draw(); }, undefined, true),
          segControl([{ value: 'none', label: 'Stats unchanged' }, { value: 'quick', label: 'Quick %' }, { value: 'fine', label: 'Fine-tune' }], e.mode, (v) => {
            if (v === 'fine' && e.hp === 0 && e.attack === 0 && e.defense === 0 && e.spatk === 0 && e.spdef === 0 && e.speed === 0) {
              Object.assign(e, currentStats(e.species));
            }
            e.mode = v; save(); draw();
          }, false),
          h('button', { class: 'icon-btn', type: 'button', 'aria-label': 'Remove', onclick: () => { y.statEdits.splice(i, 1); save(); draw(); } }, icon('x')));
        const body = e.mode === 'fine'
          ? h('div', { class: 'grid two' }, ...STAT_KEYS.map(({ key, label }) => h('div', null,
              h('div', { class: 'row spread' }, h('span', { class: 'muted', text: label }), h('span', { class: 'mono', style: { color: 'var(--cyan)' }, text: String(e[key]) })),
              slider({ min: bounds[key].min, max: bounds[key].max, step: 1, value: e[key], format: (v) => String(v), numberInput: true, onInput: (v) => { e[key] = v; save(); } }))))
          : e.mode === 'quick'
            ? h('div', null, h('div', { class: 'row spread' }, h('span', { class: 'muted', text: 'Change the whole stat spread by' }), h('span', { class: 'mono', style: { color: 'var(--cyan)' }, text: (e.percent >= 0 ? '+' : '') + e.percent + '%' })),
              slider({ min: -90, max: 300, step: 1, value: e.percent, format: (v) => (v >= 0 ? '+' : '') + v + '%', numberInput: true, onInput: (v) => { e.percent = v; save(); } }))
            : null;
        const typesRow = gameTypes.length ? h('div', { class: 'row wrap', style: { alignItems: 'center', gap: '10px' } },
          h('span', { class: 'muted', text: 'Types' }),
          typeSelect(e.primary, sp.type1, false, (v) => { e.primary = v; save(); draw(); }),
          typeSelect(e.secondary, sp.type2, true, (v) => { e.secondary = v; save(); draw(); }),
          (e.primary || e.secondary) ? h('span', { class: 'faint', style: { fontSize: '13px' }, text: 'Becomes ' + (() => {
            const p1 = e.primary || sp.type1; let p2 = e.secondary === 'NONE' ? '' : (e.secondary || sp.type2);
            if (p2 === p1) p2 = '';
            return typeLabel(p1 || 'NORMAL') + (p2 ? ' / ' + typeLabel(p2) : '');
          })() }) : null) : null;
        return h('div', { class: 'stack', style: { padding: '12px', border: '1px solid var(--line)', borderRadius: '10px' } }, modeRow, body, typesRow);
      });
      box.replaceChildren(
        rows.length ? h('div', { class: 'stack' }, ...rows) : h('div', { class: 'muted', text: 'No Pokemon chosen.' }),
        h('div', { style: { marginTop: '10px' } }, h('button', { class: 'btn small', type: 'button', onclick: () => openPicker({ title: 'Modify a Pokemon', items: S.species, label: (s) => s.name, sub: (s) => '#' + s.n, onPick: (s) => { if (!y.statEdits.some((e) => e.species === s.n)) { y.statEdits.push({ species: s.n, mode: 'quick', percent: 10, hp: 0, attack: 0, defense: 0, spatk: 0, spdef: 0, speed: 0, primary: '', secondary: '' }); save(); draw(); } } }) }, icon('plus'), 'Modify a Pokemon')),
        h('div', { class: 'faint', style: { fontSize: '13px' }, text: 'Runs after the automatic stat floor above and after any whole-dex base stat or type randomization, so this edit is always the final word for that Pokemon.' }));
    };
    draw();
    return h('div', { class: 'card stack' }, sectionHead('Pokemon modifier', 'Pick one Pokemon, see its real base stats and types, then raise or lower its whole spread by a percentage (Quick %), set each stat precisely (Fine-tune), and change its types (for example Milotic as Water and Fairy).'), box);
  })();

  // --- evolutions
  const evoCard = (() => {
    const box = h('div', { class: 'stack' });
    const limited = S.rom.generation <= 2;
    const maxSlots = (f && f.maxEvolutions) ? f.maxEvolutions : 8;
    let inspectedSpecies = 0;
    const typeByValue = (v) => S.evoTypes.find((t) => t.value === v) || { level: false, item: false, move: false, species: false, label: v };
    const describeEvo = (evo) => {
      const t = typeByValue(evo.type);
      if (t.level) return t.label + ' (Lv ' + (evo.extra || 0) + ')';
      if (t.item) { const it = (S.items || []).find((x) => x.id === evo.extra); return t.label + (it ? ' (' + it.name + ')' : ''); }
      if (t.move) { const mv = (S.moves || []).find((x) => x.n === evo.extra); return t.label + (mv ? ' (' + mv.name + ')' : ''); }
      if (t.species) { const sp = (S.species || []).find((x) => x.n === evo.extra); return t.label + (sp ? ' (' + sp.name + ')' : ''); }
      return t.label;
    };
    let conflictIndices = new Set();
    let conflictKey = '';
    async function refreshConflicts() {
      const key = JSON.stringify(y.evolutions);
      if (key === conflictKey) return;
      conflictKey = key;
      try {
        const r = await api('/api/evolution-conflicts', { evolutions: y.evolutions });
        if (JSON.stringify(y.evolutions) !== key) return;
        conflictIndices = new Set(r.conflicts || []);
      } catch (e) { conflictIndices = new Set(); }
      draw();
    }
    const buildInspector = () => {
      const sp = inspectedSpecies ? (S.species || []).find((x) => x.n === inspectedSpecies) : null;
      if (!sp) {
        return h('div', { class: 'stack', style: { padding: '12px', border: '1px solid var(--line)', borderRadius: '10px' } },
          h('div', { class: 'row spread wrap' },
            h('span', { class: 'field', text: 'Inspect a Pokemon\'s current evolutions' }),
            speciesButton(0, (n) => { inspectedSpecies = n; draw(); }, 'Inspect Pokemon')),
          h('div', { class: 'faint', style: { fontSize: '13px' }, text: 'Pick any Pokemon (for example Eevee, Gloom or Poliwhirl) to see its current evolutions, check free slots, and edit or remove them directly.' }));
      }
      const removedTos = new Set(y.removals.filter((r) => r.from === sp.n).map((r) => r.to));
      const pendingByTo = new Map();
      y.evolutions.forEach((e, idx) => { if (e.from === sp.n && e.to) pendingByTo.set(e.to, { e, idx }); });
      const effective = [];
      (sp.evolutions || []).forEach((base) => {
        if (removedTos.has(base.to)) return;
        const edited = pendingByTo.get(base.to);
        effective.push({ to: base.to, toName: base.toName, type: edited ? edited.e.type : base.type, extra: edited ? edited.e.extra : base.extra, isNew: false, edited: !!edited });
      });
      pendingByTo.forEach(({ e }, to) => {
        if (!(sp.evolutions || []).some((b) => b.to === to) && !removedTos.has(to)) {
          const tsp = (S.species || []).find((x) => x.n === to);
          effective.push({ to, toName: tsp ? tsp.name : ('#' + to), type: e.type, extra: e.extra, isNew: true, edited: true });
        }
      });
      const full = !limited && effective.length >= maxSlots;
      const list = effective.length
        ? effective.map((ev) => h('div', { class: 'row spread wrap', style: { padding: '6px 8px', borderRadius: '8px', background: 'rgba(255,255,255,.03)' } },
            h('div', { class: 'row wrap', style: { gap: '8px', alignItems: 'center' } },
              h('b', { 'data-no-i18n': true, text: '→ ' + ev.toName }),
              h('span', { class: 'muted', style: { fontSize: '13px' }, text: describeEvo(ev) }),
              ev.edited ? h('span', { class: 'pill cyan', text: 'Edited' }) : null),
            h('div', { class: 'row', style: { gap: '6px' } },
              h('button', { class: 'btn small', type: 'button', text: 'Edit', onclick: () => {
                const existing = y.evolutions.find((x) => x.from === sp.n && x.to === ev.to);
                if (!existing) { y.evolutions.push({ from: sp.n, to: ev.to, type: limited ? 'LEVEL' : ev.type, extra: ev.extra || (limited ? 30 : 0) }); save(); draw(); }
              } }),
              !limited ? h('button', { class: 'btn small', type: 'button', text: 'Remove', onclick: () => {
                const idx = y.evolutions.findIndex((x) => x.from === sp.n && x.to === ev.to);
                if (idx >= 0) y.evolutions.splice(idx, 1);
                if (!ev.isNew && !y.removals.some((r) => r.from === sp.n && r.to === ev.to)) y.removals.push({ from: sp.n, to: ev.to });
                save(); draw();
              } }) : null)))
        : [h('div', { class: 'faint', style: { fontSize: '13px' }, text: 'This Pokemon has no current evolutions.' })];
      return h('div', { class: 'stack', style: { padding: '12px', border: '1px solid var(--line)', borderRadius: '10px' } },
        h('div', { class: 'row spread wrap' },
          h('div', { class: 'row wrap', style: { gap: '8px', alignItems: 'center' } },
            speciesButton(sp.n, (n) => { inspectedSpecies = n; draw(); }, 'Inspect Pokemon'),
            !limited ? h('span', { class: 'pill ' + (full ? 'bad' : 'ok'), text: effective.length + ' / ' + maxSlots + ' slots' }) : null),
          h('div', { class: 'row', style: { gap: '6px' } },
            !limited ? h('button', { class: 'btn small', type: 'button', disabled: full, text: 'Add evolution', onclick: () => { y.evolutions.push({ from: sp.n, to: 0, type: 'STONE', extra: 0 }); save(); draw(); } }) : null,
            h('button', { class: 'icon-btn', type: 'button', 'aria-label': 'Close', onclick: () => { inspectedSpecies = 0; draw(); } }, icon('x')))),
        full ? h('div', { class: 'notice', text: 'All evolution slots for this Pokemon are full. Edit an existing evolution directly or remove one to free a slot.' }) : null,
        ...list);
    };
    const draw = () => {
      refreshConflicts();
      const rows = y.evolutions.map((e, i) => {
        const t = typeByValue(e.type);
        const sel = h('select', { 'aria-label': 'Method', style: { maxWidth: '220px' } }, S.evoTypes.filter((x) => !limited || x.value === 'LEVEL').map((x) => h('option', { value: x.value, text: x.label })));
        sel.value = e.type;
        sel.addEventListener('change', () => { e.type = sel.value; e.extra = 0; save(); draw(); });
        let extra;
        if (t.level) extra = h('input', { type: 'number', min: 2, max: 100, value: e.extra || 30, 'aria-label': 'Level', style: { maxWidth: '220px' }, onchange: (ev) => { e.extra = clamp(Number(ev.target.value) || 2, 2, 100); save(); draw(); } });
        else if (t.item) extra = itemButton(e.extra, (id) => { e.extra = id; save(); draw(); }, undefined, e.type.startsWith('STONE'));
        else if (t.move) extra = moveButton(e.extra, (id) => { e.extra = id; save(); draw(); });
        else if (t.species) extra = speciesButton(e.extra, (n) => { e.extra = n; save(); draw(); });
        else extra = h('span', { class: 'faint', text: 'no extra' });
        if (t.level && !e.extra) e.extra = 30;
        const conflicted = conflictIndices.has(i);
        return h('div', { class: 'stack', style: { padding: '12px', border: '1px solid ' + (conflicted ? 'var(--red)' : 'var(--line)'), borderRadius: '10px' } },
          h('div', { class: 'row spread wrap' },
            h('div', { class: 'row wrap', style: { flex: '1', minWidth: '0' } },
              speciesButton(e.from, (n) => { e.from = n; save(); draw(); }, 'Evolves from'),
              h('span', { class: 'faint', text: '→' }),
              speciesButton(e.to, (n) => { e.to = n; save(); draw(); }, 'Into')),
            h('button', { class: 'icon-btn', type: 'button', 'aria-label': 'Remove', onclick: () => { y.evolutions.splice(i, 1); save(); draw(); } }, icon('x'))),
          h('div', { class: 'grid two' }, h('div', null, h('label', { class: 'field', text: 'How' }), sel), h('div', null, h('label', { class: 'field', text: 'Detail' }), extra)),
          conflicted ? h('div', { class: 'notice bad' }, h('span', { text: 'This uses the same trigger' }), ' (', h('span', { text: t.label }), ') ', h('span', { text: 'as another evolution of this Pokemon, so one of them could never happen. Whichever is applied second is skipped.' })) : null);
      });
      const dupes = y.evolutions.filter((e, i) => y.evolutions.findIndex((o) => o.from === e.from && o.to === e.to) !== i);
      box.replaceChildren(
        limited ? h('div', { class: 'notice note', text: 'In this generation the game can only store the level of an existing level evolution, so only that kind of change works. Other edits are skipped with a note in the log.' }) : null,
        buildInspector(),
        y.evolutions.length ? h('div', { class: 'stack', style: { maxHeight: '560px', overflowY: 'auto', paddingRight: '6px' } }, ...rows) : h('div', { class: 'muted', text: 'No evolution is changed. Add one, for example Eevee into Umbreon with a Moon Stone.' }),
        dupes.length ? h('div', { class: 'notice', text: 'Two rows change the same evolution (the same from and into): only the last one counts.' }) : null,
        h('div', { class: 'row wrap' },
          h('button', { class: 'btn small', type: 'button', onclick: () => { y.evolutions.push({ from: 0, to: 0, type: limited ? 'LEVEL' : 'STONE', extra: 0 }); save(); draw(); } }, icon('plus'), 'Change or add an evolution'),
          h('button', { class: 'btn small', type: 'button', disabled: limited, onclick: () => { y.removals.push({ from: 0, to: 0 }); save(); draw(); } }, icon('plus'), 'Remove an evolution')),
        y.removals.length ? h('table', { class: 'table' }, h('tbody', null, y.removals.map((r, i) => h('tr', null, h('td', null, speciesButton(r.from, (n) => { r.from = n; save(); draw(); }, 'From')), h('td', { style: { width: '90px', textAlign: 'center' }, class: 'faint', text: 'no longer →' }), h('td', null, speciesButton(r.to, (n) => { r.to = n; save(); draw(); }, 'Into')), h('td', { style: { width: '40px' } }, h('button', { class: 'icon-btn', type: 'button', 'aria-label': 'Remove', onclick: () => { y.removals.splice(i, 1); save(); draw(); } }, icon('x'))))))) : null);
    };
    draw();
    return h('div', { class: 'card stack' }, sectionHead('Evolutions', 'Choose how Pokemon evolve. The program checks that two evolutions of one Pokemon never use the same trigger.'), box);
  })();

  // --- fully evolved by level (independent of "Make Evolutions Easier")
  const fullEvoCard = (() => {
    const box = h('div', { class: 'stack' });
    const draw = () => {
      const on = y.fullyEvolvedByLevel > 0;
      if (on) S.fullEvoMemory = y.fullyEvolvedByLevel;
      const lbl = h('span', { class: 'mono', style: { color: 'var(--cyan)' }, text: 'level ' + y.fullyEvolvedByLevel });
      const sw = (() => { const i = h('input', { type: 'checkbox', 'aria-label': 'Maximum level-based evolution threshold' }); i.checked = on; i.addEventListener('change', () => { y.fullyEvolvedByLevel = i.checked ? (S.fullEvoMemory || 40) : 0; save(); draw(); }); return h('label', { class: 'switch' }, i, h('span', { class: 'track' }), h('span', { class: 'thumb' })); })();
      box.replaceChildren(
        h('div', { class: 'opt' }, h('div', { class: 'name' }, h('span', { class: 't', text: 'Maximum level-based evolution threshold' }),
          infoButton('Level thresholds above this ceiling are lowered (intermediate stages to about 75% of the ceiling). This ceiling alone leaves weather and other special requirements unchanged; Make Evolutions Easier removes them. Neither option forces every trainer Pokemon to evolve. Evolution methods change for your Pokemon, rivals and all other trainers.', WIKI.makeEvolutionsEasier)), sw),
        on ? h('div', { class: 'stack' },
          h('div', { class: 'row spread' }, h('label', { class: 'field', text: 'Evolution level ceiling' }), lbl),
          slider({ min: 15, max: 60, step: 1, value: y.fullyEvolvedByLevel, format: (v) => 'level ' + v, onInput: (v) => { y.fullyEvolvedByLevel = v; S.fullEvoMemory = v; save(); lbl.textContent = 'level ' + v; } }),
          h('div', { class: 'faint', style: { fontSize: '13px' }, text: 'Only level-up evolutions move earlier. Stone, trade and friendship evolutions keep their method (a stone Pokemon can already evolve at any level). Applies to all Pokemon in the game, rivals included. Trainers whose Pokemon are set to "evolve as far as possible" follow these new levels. If you also use the evolution level scale below, it is applied afterwards, on top of this.' })) : h('div', { class: 'faint', style: { fontSize: '13px' }, text: 'Off: evolution levels are not changed by this rule.' }));
    };
    draw();
    return h('div', { class: 'card stack' }, sectionHead('Earlier level evolutions', 'Lower late evolution thresholds. Special requirements still apply; this does not force trainer teams to evolve.'), box);
  })();

  // --- unified stone evolutions card (merged 13/12/2026)
  const stoneCard = (() => {
    const gen12 = S.rom.generation <= 2;
    const lvlIn = h('input', { type: 'checkbox', 'aria-label': 'Stone evolutions can also be reached by leveling', disabled: gen12 });
    lvlIn.checked = !!y.stoneEvolutionsAlsoLevel;
    lvlIn.addEventListener('change', () => { y.stoneEvolutionsAlsoLevel = lvlIn.checked; save(); });
    const lrnIn = h('input', { type: 'checkbox', 'aria-label': 'New random moves at pre-evolution levels' });
    lrnIn.checked = !!y.stoneEvolutionLearnsets;
    lrnIn.addEventListener('change', () => { y.stoneEvolutionLearnsets = lrnIn.checked; save(); });
    return h('div', { class: 'card stack' },
      sectionHead('Stone evolutions', 'Alternative level-up routes and learnsets for stone-evolving Pokemon.'),
      h('div', { class: 'opt' + (gen12 ? ' dep-off' : '') },
        h('div', { class: 'name' }, h('span', { class: 't', text: 'Stone evolutions can also be reached by leveling' }),
          infoButton('Pokemon that evolve with a stone (including multi-branch species such as Gloom, Poliwhirl, Kirlia and Snorunt when free slots exist) also gain a distinct, non-colliding level-up evolution route. The original stone still works. Species with no free slots (such as Eevee) or anything you edit yourself in the Evolutions card are left untouched. Not implemented in Gen 1 and 2.', 'options/pokemon.html#stoneEvolutionsAlsoLevel')),
        h('label', { class: 'switch' }, lvlIn, h('span', { class: 'track' }), h('span', { class: 'thumb' }))),
      gen12 ? h('div', { class: 'faint', style: { fontSize: '12.5px' }, text: 'Level-up alternatives are not implemented for Gen 1 and 2.' }) : null,
      h('div', { class: 'opt' },
        h('div', { class: 'name' }, h('span', { class: 't', text: 'Stone-evolution learnsets: new random moves at pre-evolution levels' }),
          infoButton('Keeps the stone evolution\'s own moves and fills missing learning levels with new random moves, excluding moves from its pre-evolutions. Separate trainer learnsets get their own draw. Metronome-only mode takes priority.', 'options/pokemon.html#stoneEvolutionLearnsets')),
        h('label', { class: 'switch' }, lrnIn, h('span', { class: 'track' }), h('span', { class: 'thumb' }))));
  })();

  // --- evolution level scale
  // Moved out of evoCard and given its own explicit toggle (11/10/2026, web UI feedback item 28). It used to be
  // a bare slider with no visible on/off state (0% silently meant "off"), and it lived at the bottom of the
  // custom-evolutions card with no visual link to "Make Evolutions Easier" even though the two interact: see
  // GameRandomizer.maybeApplyEvolutionImprovements() (Make Evolutions Easier) running BEFORE
  // maybeEditEvolutionLevels() (this scale), so when both are on, this percentage is taken off the level
  // Make Evolutions Easier already produced, not the original vanilla level. renderPokemonSection() below
  // groups this card with the native "Evolution fixes" group (which holds Make Evolutions Easier) under one
  // "Evolution timing" family heading, the same pattern used for the Base Stats family.
  const evoScaleCard = (() => {
    const box = h('div', { class: 'stack' });
    const exampleLevel = f.exampleEvolutionLevel;
    const SCALE_SCOPES = [
      { value: 'all', label: 'All stages' },
      { value: 'non_final', label: 'Early & middle only' },
      { value: 'final_only', label: 'Final stages only' },
    ];
    const draw = () => {
      const s = y.evolutionScale;
      if (!s.scope) s.scope = 'all';
      if (s.minGap == null) s.minGap = 10;
      if (s.singleFloor == null) s.singleFloor = 30;
      const previewFrom = exampleLevel ? Math.max(exampleLevel, s.minLevel) : null;
      const preview = previewFrom && s.enabled
        ? 'Level ' + previewFrom + ' -> approximately Level ' + Math.max(2, Math.round(previewFrom * (1 - s.percent / 100)))
        : null;
      const minLbl = h('span', { class: 'mono', style: { color: 'var(--cyan)' }, text: String(s.minLevel) });
      const pctLbl = h('span', { class: 'mono', style: { color: 'var(--cyan)' }, text: '-' + s.percent + '%' });
      const gapLbl = h('span', { class: 'mono', style: { color: 'var(--cyan)' }, text: s.minGap > 0 ? ('+' + s.minGap + ' levels') : 'Off' });
      const singleFloorLbl = h('span', { class: 'mono', style: { color: 'var(--cyan)' }, text: s.singleFloor > 0 ? ('Lv ' + s.singleFloor) : 'Off' });
      box.replaceChildren(
        h('div', { class: 'opt' },
          h('div', { class: 'name' }, h('span', { class: 't', text: 'Lower high-level evolutions' }),
            infoButton('Lowers level-up evolutions at or above the chosen level by a percentage. Applied BEFORE "Fully evolved by level" so the level cap acts as a true ceiling without double-reducing. Custom evolutions you set manually are never touched.')),
          (() => { const i = h('input', { type: 'checkbox' }); i.checked = s.enabled; i.addEventListener('change', () => { s.enabled = i.checked; save(); draw(); }); return h('label', { class: 'switch' }, i, h('span', { class: 'track' }), h('span', { class: 'thumb' })); })()),
        !s.enabled ? h('div', { class: 'faint', style: { fontSize: '12.5px' }, text: 'Turn on the switch above to adjust the threshold, percentage, stage scope, and minimum gap.' }) : null,
        h('div', { class: 'stack' + (s.enabled ? '' : ' dep-off') },
          h('div', { class: 'row spread' }, h('label', { class: 'field', text: 'From level' }), minLbl),
          slider({ min: 2, max: 60, step: 1, value: s.minLevel, format: (v) => 'from level ' + v, disabled: !s.enabled, onInput: (v) => { s.minLevel = v; save(); minLbl.textContent = String(v); }, onCommit: () => draw() }),
          h('div', { class: 'row spread' }, h('label', { class: 'field', text: 'Lower by' }), pctLbl),
          slider({ min: 5, max: 90, step: 5, value: s.percent, format: (v) => '-' + v + '%', disabled: !s.enabled, onInput: (v) => { s.percent = v; save(); pctLbl.textContent = '-' + v + '%'; }, onCommit: () => draw() }),
          h('div', { class: 'stack', style: { gap: '6px', marginTop: '4px' } },
            h('div', { class: 'name' },
              h('span', { class: 't', text: 'Apply percentage to' }),
              infoButton('All stages: scales every eligible level evolution. Early & middle only: lowers first/middle evolutions (e.g. Mankey -> Primeape) while leaving final evolutions (e.g. Primeape -> Annihilape) untouched. Final stages only: lowers only final evolutions.')),
            segControl(SCALE_SCOPES, s.scope, (v) => { s.scope = v; save(); draw(); }, false, !s.enabled)),
          h('div', { class: 'row spread', style: { marginTop: '4px' } },
            h('div', { class: 'name' },
              h('label', { class: 'field', text: 'Minimum gap between stages' }),
              infoButton('Keeps at least this many levels between consecutive stages in a 3-stage line so scaling never crams stage 2 and stage 3 right next to each other (never raises an evolution above its original level).')),
            gapLbl),
          slider({ min: 0, max: 20, step: 1, value: s.minGap, format: (v) => v > 0 ? ('+' + v + ' levels') : 'Off', disabled: !s.enabled, onInput: (v) => { s.minGap = v; save(); gapLbl.textContent = v > 0 ? ('+' + v + ' levels') : 'Off'; }, onCommit: () => draw() }),
          preview ? h('div', { class: 'faint', style: { fontSize: '13px' }, text: preview + ' (rounded, for a representative evolution level in this game).' }) : null,
          h('div', { class: 'faint', style: { fontSize: '13px' }, text: 'Applied BEFORE "Fully evolved by level" and "Make Evolutions Easier" so capped evolutions (e.g. Lv 40) are never double-reduced. Custom evolutions you set manually are never lowered.' })),
        h('div', { class: 'stack', style: { marginTop: '6px', paddingTop: '10px', borderTop: '1px solid var(--border)', gap: '6px' } },
          h('div', { class: 'row spread' },
            h('div', { class: 'name' },
              h('label', { class: 'field', text: 'Strong single-evolution floor' }),
              infoButton('Minimum evolution level for strong 2-stage lines (final BST 480+, such as Feebas -> Milotic, Wimpod -> Golisopod, or Onix -> Steelix). Applies to both percentage scaling and stone/item-to-level evolutions. Set to 0 (Off) to disable.')),
            singleFloorLbl),
          slider({ min: 0, max: 50, step: 1, value: s.singleFloor, format: (v) => v > 0 ? ('Lv ' + v) : 'Off', onInput: (v) => { s.singleFloor = v; save(); singleFloorLbl.textContent = v > 0 ? ('Lv ' + v) : 'Off'; }, onCommit: () => draw() })));
    };
    draw();
    return h('div', { class: 'card stack' }, sectionHead('Evolution level scale', 'Make high-level evolutions happen earlier, by a percentage instead of a fixed level.'), box);
  })();

  // spriteCard is built but deliberately left out of the object below (11/10/2026, web UI feedback item 10):
  // the user decided player sprite replacement should not be exposed as a web control for the v1.0.0 release.
  // The underlying feature (DsPlayerSprites, the CLI's --player-sprite and --player-sprite-female flags,
  // /api/player-sprites/export) is untouched and still usable from the CLI. Do not expose spriteCard anywhere
  // in this interface without checking with the user first.
  // --- unified static and trade Pokemon card (merged 14/12/2026)
  const staticAndTradeCard = (() => {
    const sLeg = h('input', { type: 'checkbox', 'aria-label': 'Exclude legendaries and mythicals from static and gift Pokemon' });
    sLeg.checked = !!y.staticNoLegendaries;
    sLeg.addEventListener('change', () => { y.staticNoLegendaries = sLeg.checked; save(); });
    const tLeg = h('input', { type: 'checkbox', 'aria-label': 'Exclude legendaries and mythicals from in-game trades' });
    tLeg.checked = !!y.tradeNoLegendaries;
    tLeg.addEventListener('change', () => { y.tradeNoLegendaries = tLeg.checked; save(); });
    const rows = [
      h('div', { class: 'faint', style: { fontSize: '12px', fontWeight: '700', textTransform: 'uppercase', letterSpacing: '.06em' }, text: 'Static and gift encounters' }),
      h('div', { class: 'opt' },
        h('div', { class: 'name' }, h('span', { class: 't', text: 'Exclude legendaries and mythicals' }),
          infoButton('Removes legendaries and mythicals from the replacement pool for static and gift Pokemon. Falls back automatically if no eligible species remain.')),
        h('label', { class: 'switch' }, sLeg, h('span', { class: 'track' }), h('span', { class: 'thumb' })))
    ];
    if (S.rom && S.rom.generation >= 7) {
      const sUb = h('input', { type: 'checkbox', 'aria-label': 'Exclude Ultra Beasts from static and gift Pokemon' });
      sUb.checked = !!y.staticNoUltraBeasts;
      sUb.addEventListener('change', () => { y.staticNoUltraBeasts = sUb.checked; save(); });
      rows.push(h('div', { class: 'opt' },
        h('div', { class: 'name' }, h('span', { class: 't', text: 'Also exclude Ultra Beasts' }),
          infoButton('Also removes Ultra Beasts from the static and gift replacement pool in Gen 7.')),
        h('label', { class: 'switch' }, sUb, h('span', { class: 'track' }), h('span', { class: 'thumb' }))));
    }
    rows.push(
      h('div', { class: 'faint', style: { fontSize: '12px', fontWeight: '700', textTransform: 'uppercase', letterSpacing: '.06em', marginTop: '6px' }, text: 'In-game trades' }),
      h('div', { class: 'opt' },
        h('div', { class: 'name' }, h('span', { class: 't', text: 'Exclude legendaries and mythicals' }),
          infoButton('Removes legendaries and mythicals from randomized in-game trade rewards and requests. Falls back automatically if no eligible species remain.')),
        h('label', { class: 'switch' }, tLeg, h('span', { class: 'track' }), h('span', { class: 'thumb' }))));
    if (S.rom && S.rom.generation >= 7) {
      const tUb = h('input', { type: 'checkbox', 'aria-label': 'Exclude Ultra Beasts from in-game trades' });
      tUb.checked = !!y.tradeNoUltraBeasts;
      tUb.addEventListener('change', () => { y.tradeNoUltraBeasts = tUb.checked; save(); });
      rows.push(h('div', { class: 'opt' },
        h('div', { class: 'name' }, h('span', { class: 't', text: 'Also exclude Ultra Beasts' }),
          infoButton('Also removes Ultra Beasts from randomized in-game trades in Gen 7.')),
        h('label', { class: 'switch' }, tUb, h('span', { class: 'track' }), h('span', { class: 'thumb' }))));
    }
    const support = f.tradeAnyPokemon || { available: false, reason: 'Support has not been checked for this game.' };
    const anyIn = h('input', { type: 'checkbox', 'aria-label': 'Offer any Pokemon in in-game trades', disabled: !support.available });
    anyIn.checked = !!y.tradeAnyPokemon;
    anyIn.addEventListener('change', () => { y.tradeAnyPokemon = anyIn.checked; save(); });
    rows.push(h('div', { class: 'opt' + (support.available ? '' : ' dep-off') },
      h('div', { class: 'name' }, h('span', { class: 't', text: 'Offer any Pokemon in in-game trades' }),
        infoButton(support.available ? 'Let NPCs accept any Pokemon while keeping the configured trade reward. Other native restrictions, such as eggs, still apply.' : support.reason)),
      h('label', { class: 'switch' }, anyIn, h('span', { class: 'track' }), h('span', { class: 'thumb' }))));
    return h('div', { class: 'card stack' },
      sectionHead('Static and trade Pokemon', 'Filter legendaries and mythicals from static gifts and in-game trades, or allow offering any Pokemon.'),
      ...rows);
  })();

  const gauntletCard = (() => {
    const box = h('div', { class: 'stack' });
    const draw = () => {
      const mode = y.gauntletMode || 'cap';
      const cap = y.gauntletCap || 3;
      const capLbl = h('span', { class: 'mono', style: { color: 'var(--cyan)' }, text: String(cap) });
      const modeDesc = {
        cap: 'Cap team size (recommended): trainers in back-to-back no-heal gauntlets (like the Kimono Girls) can still get extra Pokemon, but their team is capped at ' + cap + ' Pokemon so you do not face 5 consecutive 6-Pokemon teams without healing. Never shrinks an original team.',
        skip: 'Skip extras: trainers inside a no-heal gauntlet keep their original team size and receive 0 extra Pokemon, even if you added extra Pokemon to bosses/important trainers.',
        last_only: 'Last member only: earlier trainers in a gauntlet keep their original team size, and only the final trainer of the gauntlet gets the extra Pokemon.',
        off: 'Off: no gauntlet protection. Every trainer in a back-to-back sequence gets the full extra Pokemon and random battle style rules.'
      };
      const defaultEarlySteps = () => {
        const rn = String((S.rom && S.rom.name) || '').toLowerCase();
        if (rn.includes('boundless')) return [{ maxBaseLevel: 6, maxPokemon: 2 }, { maxBaseLevel: 14, maxPokemon: 3 }, { maxBaseLevel: 20, maxPokemon: 4 }];
        if (rn.includes('black 2') || rn.includes('white 2') || rn.includes('negro 2') || rn.includes('blanco 2')) return [{ maxBaseLevel: 6, maxPokemon: 2 }, { maxBaseLevel: 13, maxPokemon: 3 }, { maxBaseLevel: 18, maxPokemon: 4 }];
        if (rn.includes('black') || rn.includes('white') || rn.includes('negro') || rn.includes('blanco')) return [{ maxBaseLevel: 7, maxPokemon: 2 }, { maxBaseLevel: 8, maxPokemon: 3 }, { maxBaseLevel: 14, maxPokemon: 4 }];
        if (rn.includes('heartgold') || rn.includes('soulsilver')) return [{ maxBaseLevel: 6, maxPokemon: 4 }, { maxBaseLevel: 10, maxPokemon: 5 }];
        if (rn.includes('gold') || rn.includes('silver') || rn.includes('crystal')) return [{ maxBaseLevel: 6, maxPokemon: 4 }, { maxBaseLevel: 8, maxPokemon: 5 }];
        if (rn.includes('yellow') || rn.includes('amarillo')) return [{ maxBaseLevel: 7, maxPokemon: 3 }, { maxBaseLevel: 9, maxPokemon: 4 }, { maxBaseLevel: 12, maxPokemon: 5 }];
        if (rn.includes('fire') || rn.includes('leaf') || rn.includes('rojo') || rn.includes('verde') || rn.includes('red') || rn.includes('blue')) return [{ maxBaseLevel: 7, maxPokemon: 3 }, { maxBaseLevel: 9, maxPokemon: 4 }, { maxBaseLevel: 14, maxPokemon: 5 }];
        if (rn.includes('sun') || rn.includes('moon') || rn.includes('sol') || rn.includes('luna') || rn.includes('nexus')) return [{ maxBaseLevel: 7, maxPokemon: 3 }, { maxBaseLevel: 10, maxPokemon: 5 }];
        if (rn.includes(' x') || rn.includes(' y')) return [{ maxBaseLevel: 6, maxPokemon: 3 }, { maxBaseLevel: 12, maxPokemon: 5 }];
        return [{ maxBaseLevel: 6, maxPokemon: 4 }, { maxBaseLevel: 9, maxPokemon: 5 }];
      };
      const ensureEarlySteps = () => {
        if (!Array.isArray(y.earlyGameCustomSteps) || !y.earlyGameCustomSteps.length) {
          y.earlyGameCustomSteps = defaultEarlySteps();
        }
        return y.earlyGameCustomSteps;
      };
      const earlyMode = y.earlyGameTeamCapMode || (y.earlyGameTeamCap !== false ? 'safe' : 'yolo');
      const earlyDesc = {
        safe: 'Safe Pokemon limits (default): caps early trainers using this game\'s real starter + route + fishing-rod progression (scaled automatically by your level modifier) and keeps Rival 1 fair.',
        custom: 'Custom: define your own base-level cutoffs and max Pokemon per stage (scaled automatically by your level modifier). Above your last cutoff, teams unlock up to 6 Pokemon.',
        yolo: 'YOLO: ignores all early-game route limits and gives every trainer (including early routes and Rival 1) your full extra Pokemon count. Good luck.',
      };
      let customBox = null;
      if (earlyMode === 'custom') {
        const steps = ensureEarlySteps();
        const headerRow = h('div', {
          style: { display: 'grid', gridTemplateColumns: '1fr 1fr 32px', gap: '8px', alignItems: 'center', fontSize: '12px', fontWeight: '600', color: 'var(--muted)' }
        },
          h('span', { text: 'Up to base Lv' }),
          h('span', { text: 'Max Pokemon' }),
          h('span', { text: '' }),
        );
        const stepRows = steps.map((st, idx) => {
          const lvlIn = h('input', {
            type: 'number', min: 1, max: 100, value: st.maxBaseLevel,
            style: { width: '100%', padding: '6px 8px' },
            onchange: (e) => {
              st.maxBaseLevel = Math.max(1, Math.min(100, parseInt(e.target.value, 10) || 1));
              steps.sort((a, b) => a.maxBaseLevel - b.maxBaseLevel);
              save();
              draw();
            },
          });
          const capIn = h('input', {
            type: 'number', min: 1, max: 6, value: st.maxPokemon,
            style: { width: '100%', padding: '6px 8px' },
            onchange: (e) => {
              st.maxPokemon = Math.max(1, Math.min(6, parseInt(e.target.value, 10) || 1));
              save();
              draw();
            },
          });
          const rmBtn = h('button', {
            type: 'button', class: 'btn', text: '×',
            disabled: steps.length <= 1,
            style: { padding: '4px 0', width: '32px', textAlign: 'center' },
            onclick: () => { if (steps.length > 1) { steps.splice(idx, 1); save(); draw(); } },
          });
          return h('div', {
            style: { display: 'grid', gridTemplateColumns: '1fr 1fr 32px', gap: '8px', alignItems: 'center' }
          }, lvlIn, capIn, rmBtn);
        });
        const rivalChip = h('button', {
          type: 'button',
          class: 'chip' + (y.earlyGameProtectRival1 !== false ? ' on' : ''),
          text: 'Keep Rival 1 at original size',
          onclick: () => { y.earlyGameProtectRival1 = !(y.earlyGameProtectRival1 !== false); save(); draw(); },
        });
        customBox = h('div', {
          class: 'stack',
          style: { gap: '8px', padding: '10px 12px', border: '1px solid var(--border)', borderRadius: '10px', background: 'var(--bg-soft, rgba(255,255,255,0.02))' }
        },
          h('div', { class: 'row wrap', style: { gap: '6px', alignItems: 'center' } },
            rivalChip,
            h('button', {
              type: 'button', class: 'chip', text: 'Reset to game defaults',
              onclick: () => { y.earlyGameCustomSteps = defaultEarlySteps(); save(); draw(); },
            }),
            h('button', {
              type: 'button', class: 'btn', text: '+ Add level step',
              disabled: steps.length >= 6,
              style: { marginLeft: 'auto', padding: '5px 10px', fontSize: '12.5px' },
              onclick: () => {
                if (steps.length >= 6) return;
                const prev = steps[steps.length - 1];
                steps.push({ maxBaseLevel: Math.min(100, prev.maxBaseLevel + 4), maxPokemon: Math.min(6, prev.maxPokemon + 1) });
                steps.sort((a, b) => a.maxBaseLevel - b.maxBaseLevel);
                save();
                draw();
              },
            })),
          headerRow,
          ...stepRows,
          h('div', { class: 'muted', style: { fontSize: '12px' }, text: 'Evaluated on base (pre-modifier) levels; scales automatically with your level modifier. Above the last step, teams unlock up to 6 Pokemon.' })
        );
      }
      box.replaceChildren(
        segControl([
          { value: 'cap', label: 'Cap team size' },
          { value: 'skip', label: 'Skip extras' },
          { value: 'last_only', label: 'Last member only' },
          { value: 'off', label: 'Off' }
        ], mode, (v) => { y.gauntletMode = v; save(); draw(); }),
        mode === 'cap'
          ? h('div', { class: 'stack' },
              h('div', { class: 'row spread' }, h('label', { class: 'field', text: 'Max Pokemon per gauntlet member' }), capLbl),
              slider({ min: 1, max: 6, step: 1, value: cap, format: (v) => v + ' Pokemon', onInput: (v) => { y.gauntletCap = v; save(); draw(); } }))
          : null,
        h('div', { class: 'muted', style: { fontSize: '13.5px' }, text: modeDesc[mode] || modeDesc.cap }),
        h('div', { class: 'stack', style: { marginTop: '6px', paddingTop: '10px', borderTop: '1px solid var(--border)', gap: '6px' } },
          h('div', { class: 'name' },
            h('span', { class: 't', text: 'Early-game extra Pokemon limits' }),
            infoButton('Choose whether early trainers are capped by this game\'s real catchable progression (Safe Pokemon limits, default), your own base-level table (Custom), or receive your full extra Pokemon count from the very first battle (YOLO).')),
          segControl([
            { value: 'safe', label: 'Safe Pokemon limits' },
            { value: 'custom', label: 'Custom' },
            { value: 'yolo', label: 'YOLO (no early limits)' }
          ], earlyMode, (v) => {
            y.earlyGameTeamCapMode = v;
            y.earlyGameTeamCap = (v !== 'yolo');
            if (v === 'custom') ensureEarlySteps();
            save();
            draw();
          }, false),
          h('div', { class: 'muted', style: { fontSize: '13px' }, text: earlyDesc[earlyMode] || earlyDesc.safe }),
          earlyMode !== 'yolo'
            ? h('div', { class: 'opt', style: { marginTop: '2px' } },
                h('div', { class: 'name' },
                  h('span', { class: 't', text: 'Hard cap: trim oversized teams (all trainers)' }),
                  infoButton('When on, early trainers (regular, important, rivals, and bosses) that exceed the stage cap are trimmed down while keeping their ace. When off, vanilla teams are never shrunk and the cap only limits extra added Pokemon.')),
                (() => {
                  const i = h('input', { type: 'checkbox' });
                  i.checked = y.earlyGameTrimOversized !== false;
                  i.addEventListener('change', () => { y.earlyGameTrimOversized = i.checked; save(); draw(); });
                  return h('label', { class: 'switch' }, i, h('span', { class: 'track' }), h('span', { class: 'thumb' }));
                })())
            : null,
          customBox));
    };
    draw();
    return h('div', { class: 'card stack' },
      sectionHead('Gauntlet-safe extra Pokemon', 'Control extra Pokemon in back-to-back no-heal fights (enabled by default).'),
      box);
  })();

  const abilityCapsuleCard = (() => {
    const supported = !!f.spoilerFreeAbilityCapsule;
    const input = h('input', { type: 'checkbox', 'aria-label': 'Hide target ability name in Ability Capsule confirmation', disabled: !supported });
    input.checked = !!y.spoilerFreeAbilityCapsule;
    input.addEventListener('change', () => { y.spoilerFreeAbilityCapsule = input.checked; save(); });
    return h('div', { class: 'card stack' + (supported ? '' : ' card-disabled') },
      sectionHead('Ability Capsule prompt', 'Keep the target ability hidden until you confirm using an Ability Capsule (Gen 6 and 7).'),
      h('div', { class: 'opt' },
        h('div', { class: 'name' }, h('span', { class: 't', text: 'Spoiler-free Ability Capsule confirmation' }),
          infoButton('Removes the target ability name from the confirmation prompt in English and Spanish so you do not see the new ability before confirming.')),
        h('label', { class: 'switch' }, input, h('span', { class: 'track' }), h('span', { class: 'thumb' }))),
      !supported ? h('p', { class: 'faint', text: 'Not supported for this game yet (currently verified for Generation 6 and 7 retail layouts; ROM hacks with backported Ability Capsules use custom text tables).' }) : null);
  })();

  const hardLevelCapsCard = (() => {
    const support = f.hardLevelCaps || { available: false, reason: 'Not implemented for this game yet.' };
    const input = h('input', { type: 'checkbox', 'aria-label': 'Enforce in-game EXP level caps', disabled: !support.available });
    input.checked = !!y.hardLevelCaps;
    input.addEventListener('change', () => { y.hardLevelCaps = input.checked; save(); });
    return h('div', { class: 'card stack' + (support.available ? '' : ' card-disabled') },
      sectionHead('Strict in-game level caps', 'Enforce the next boss level cap on battle EXP, Rare Candy and Daycare.', availabilityPill(support)),
      h('div', { class: 'opt' },
        h('div', { class: 'name' }, h('span', { class: 't', text: 'Enforce strict in-game EXP level caps' }),
          infoButton('Patches the game code so Pokemon cannot gain EXP past the next Gym Leader or League boss level cap (including Rare Candy and Daycare). Unlocks level 100 after the first Champion win.')),
        h('label', { class: 'switch' }, input, h('span', { class: 'track' }), h('span', { class: 'thumb' }))),
      h('p', { class: 'faint', text: support.available ? 'Patches the game code (asks for confirmation before saving). Uses the final randomized boss levels.' : support.reason }));
  })();

  // --- excluded abilities and excluded moves (03/12/2026)
  const makeExclusionPicker = (catalog, getIds, setIds, placeholder, emptyText) => {
    const wrap = h('div', { class: 'stack', style: { gap: '8px' } });
    const search = h('input', { type: 'text', placeholder, 'aria-label': placeholder });
    const results = h('div', { class: 'row wrap', style: { gap: '6px' } });
    const chips = h('div', { class: 'row wrap', style: { gap: '6px' } });
    const byId = new Map((catalog || []).map((x) => [x.id, x]));
    const norm = (s) => String(s || '').normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase();
    const displayDesc = (x) => (I18N.lang === 'en' ? (x.descEn || x.desc) : (x.desc || x.descEn)) || '';
    const drawResults = () => {
      const q = norm(search.value.trim());
      results.replaceChildren();
      if (!q) return;
      const selected = new Set(getIds());
      const matches = (catalog || []).filter((x) => !selected.has(x.id)
        && (norm(x.name).includes(q) || norm(x.desc).includes(q) || norm(x.descEn).includes(q) || String(x.id) === q)).slice(0, 12);
      if (!matches.length) { results.append(h('span', { class: 'faint', style: { fontSize: '13px' }, text: 'No matching entries.' })); return; }
      matches.forEach((x) => {
        const dText = displayDesc(x);
        results.append(h('button', { class: 'chip', type: 'button', 'data-no-i18n': true, title: dText || x.name, style: dText ? { textAlign: 'left', padding: '6px 10px' } : {}, onclick: () => {
          const next = Array.from(new Set([...getIds(), x.id])).sort((a, b) => a - b);
          setIds(next); search.value = ''; save(); draw();
        } },
          h('span', { style: { fontWeight: '600' }, text: '+ ' + x.name }),
          dText ? h('span', { class: 'faint', style: { display: 'block', fontSize: '11.5px', maxWidth: '340px', whiteSpace: 'normal' }, text: dText }) : null));
      });
    };
    const draw = () => {
      const ids = getIds();
      chips.replaceChildren();
      if (!ids.length) {
        chips.append(h('span', { class: 'faint', style: { fontSize: '13px' }, text: emptyText }));
      } else {
        ids.forEach((id) => {
          const item = byId.get(id);
          const name = item ? item.name : ('#' + id);
          chips.append(h('button', { class: 'chip on', type: 'button', 'data-no-i18n': true, title: item && item.desc ? item.desc + ' (Click to remove)' : 'Click to remove', text: name + ' ×', onclick: () => {
            setIds(getIds().filter((v) => v !== id)); save(); draw();
          } }));
        });
        chips.append(h('button', { class: 'chip', type: 'button', text: 'Clear all', onclick: () => { setIds([]); save(); draw(); } }));
      }
      drawResults();
    };
    search.addEventListener('input', drawResults);
    draw();
    wrap.append(search, results, chips);
    return wrap;
  };

  const excludedAbilitiesCard = (() => {
    if (!S.abilities || !S.abilities.length) return h('div', { class: 'hidden' });
    if (!Array.isArray(y.excludedAbilities)) y.excludedAbilities = [];
    // Added (13/12/2026): quick category filters by canonical ability ID (language-independent, filtered to loaded ROM).
    const ABILITY_CATS = [
      ['Broken / Power', [37, 74, 25, 23, 71, 141, 3, 168, 236, 185, 169, 246, 255, 234, 86, 126, 149, 259, 260, 267, 268]],
      ['Weather', [2, 70, 45, 117, 189, 190, 191, 288, 289]],
      ['Stat boost', [153, 224, 3, 172, 128, 126, 86, 88, 192, 220, 281, 282, 293, 226]],
      ['Stat drop', [22, 183, 221, 238, 284, 285, 286, 287]],
      ['Trapping', [23, 71, 42]],
    ];
    const byId = new Map(S.abilities.map((a) => [a.id, a]));
    let activeCat = '';
    const catBar = h('div', { class: 'row wrap', style: { gap: '6px' } });
    const catBox = h('div', { class: 'stack', style: { gap: '6px' } });
    const pickerHost = h('div');
    const drawAll = () => {
      catBar.replaceChildren(
        h('span', { class: 'faint', style: { fontSize: '12.5px', alignSelf: 'center' }, text: 'Quick filters:' }),
        ...ABILITY_CATS.map(([label, ids]) => {
          const present = ids.filter((id) => byId.has(id));
          if (!present.length) return null;
          return h('button', { class: 'chip' + (activeCat === label ? ' on' : ''), type: 'button', text: label + ' (' + present.length + ')', onclick: () => {
            activeCat = activeCat === label ? '' : label;
            drawAll();
          } });
        }).filter(Boolean)
      );
      catBox.replaceChildren();
      if (activeCat) {
        const entry = ABILITY_CATS.find(([l]) => l === activeCat);
        const present = entry ? entry[1].filter((id) => byId.has(id)) : [];
        const selected = new Set(y.excludedAbilities);
        const notYet = present.filter((id) => !selected.has(id));
        catBox.append(
          h('div', { class: 'row wrap', style: { gap: '6px', padding: '8px', border: '1px dashed var(--line)', borderRadius: '8px' } },
            notYet.length ? h('button', { class: 'btn small', type: 'button', text: 'Exclude all (' + notYet.length + ')', onclick: () => {
              y.excludedAbilities = Array.from(new Set([...y.excludedAbilities, ...notYet])).sort((a, b) => a - b);
              save(); drawAll();
            } }) : h('span', { class: 'faint', style: { fontSize: '12.5px' }, text: 'All abilities in this category are excluded.' }),
            ...present.map((id) => {
              const ab = byId.get(id);
              const on = selected.has(id);
              return h('button', { class: 'chip' + (on ? ' on' : ''), type: 'button', 'data-no-i18n': true, text: (on ? '✓ ' : '+ ') + ab.name, onclick: () => {
                y.excludedAbilities = on ? y.excludedAbilities.filter((v) => v !== id) : Array.from(new Set([...y.excludedAbilities, id])).sort((a, b) => a - b);
                save(); drawAll();
              } });
            }))
        );
      }
      pickerHost.replaceChildren(makeExclusionPicker(
        S.abilities,
        () => y.excludedAbilities,
        (next) => { y.excludedAbilities = next; drawAll(); },
        'Search an ability to exclude from randomization…',
        'No abilities excluded.'
      ));
    };
    drawAll();
    return h('div', { class: 'card stack' },
      sectionHead('Excluded abilities', 'Ban specific abilities from the randomizer pool (in addition to Wonder Guard and negative-ability toggles).'),
      catBar, catBox, pickerHost);
  })();

  // Redesigned (13/12/2026): search a move first, then toggle which pools (All, Level-up, TMs, Tutors) to exclude it from.
  const excludedMovesCard = (() => {
    if (!Array.isArray(y.excludedMovesAll)) y.excludedMovesAll = [];
    if (!Array.isArray(y.excludedMovesTms)) y.excludedMovesTms = [];
    if (!Array.isArray(y.excludedMovesTutors)) y.excludedMovesTutors = [];
    if (!Array.isArray(y.excludedMovesLearnsets)) y.excludedMovesLearnsets = [];
    const POOLS = [
      ['excludedMovesAll', 'All'],
      ['excludedMovesLearnsets', 'Level-up'],
      ['excludedMovesTms', 'TMs'],
      ['excludedMovesTutors', 'Tutors'],
    ];
    const norm = (s) => String(s || '').normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase();
    const byId = new Map((S.moves || []).map((m) => [m.id, m]));
    const search = h('input', { type: 'text', placeholder: 'Search a move to exclude…', 'aria-label': 'Search a move to exclude' });
    const results = h('div', { class: 'row wrap', style: { gap: '6px' } });
    const listBox = h('div', { class: 'stack', style: { gap: '8px' } });
    const allExcludedIds = () => Array.from(new Set([
      ...y.excludedMovesAll, ...y.excludedMovesLearnsets, ...y.excludedMovesTms, ...y.excludedMovesTutors
    ])).sort((a, b) => a - b);
    const togglePool = (id, key) => {
      const has = y[key].includes(id);
      if (key === 'excludedMovesAll') {
        if (has) {
          y.excludedMovesAll = y.excludedMovesAll.filter((v) => v !== id);
        } else {
          y.excludedMovesAll = Array.from(new Set([...y.excludedMovesAll, id])).sort((a, b) => a - b);
          y.excludedMovesLearnsets = y.excludedMovesLearnsets.filter((v) => v !== id);
          y.excludedMovesTms = y.excludedMovesTms.filter((v) => v !== id);
          y.excludedMovesTutors = y.excludedMovesTutors.filter((v) => v !== id);
        }
      } else {
        y.excludedMovesAll = y.excludedMovesAll.filter((v) => v !== id);
        y[key] = has ? y[key].filter((v) => v !== id) : Array.from(new Set([...y[key], id])).sort((a, b) => a - b);
      }
      save(); draw();
    };
    const removeMove = (id) => {
      POOLS.forEach(([k]) => { y[k] = y[k].filter((v) => v !== id); });
      save(); draw();
    };
    const drawResults = () => {
      const q = norm(search.value.trim());
      results.replaceChildren();
      if (!q) return;
      const activeSet = new Set(allExcludedIds());
      const matches = (S.moves || []).filter((m) => !activeSet.has(m.id) && (norm(m.name).includes(q) || String(m.id) === q)).slice(0, 12);
      if (!matches.length) { results.append(h('span', { class: 'faint', style: { fontSize: '13px' }, text: 'No matching moves.' })); return; }
      matches.forEach((m) => {
        results.append(h('button', { class: 'chip', type: 'button', 'data-no-i18n': true, text: '+ ' + m.name, onclick: () => {
          y.excludedMovesAll = Array.from(new Set([...y.excludedMovesAll, m.id])).sort((a, b) => a - b);
          search.value = ''; save(); draw();
        } }));
      });
    };
    const draw = () => {
      const ids = allExcludedIds();
      listBox.replaceChildren();
      if (!ids.length) {
        listBox.append(h('span', { class: 'faint', style: { fontSize: '13px' }, text: 'No moves excluded. Search a move above, then pick which pools to ban it from.' }));
      } else {
        ids.forEach((id) => {
          const mv = byId.get(id);
          const inAll = y.excludedMovesAll.includes(id);
          listBox.append(h('div', { class: 'row spread wrap', style: { padding: '8px 10px', border: '1px solid var(--line)', borderRadius: '8px', gap: '8px' } },
            h('span', { style: { fontWeight: '600' }, 'data-no-i18n': true, text: mv ? mv.name : ('#' + id) }),
            h('div', { class: 'row wrap', style: { gap: '6px' } },
              ...POOLS.map(([key, label]) => {
                const active = key === 'excludedMovesAll' ? inAll : (!inAll && y[key].includes(id));
                return h('button', { class: 'chip' + (active ? ' on' : ''), type: 'button', text: label, onclick: () => togglePool(id, key) });
              }),
              h('button', { class: 'icon-btn', type: 'button', 'aria-label': 'Remove', onclick: () => removeMove(id) }, icon('x')))));
        });
        listBox.append(h('div', null, h('button', { class: 'chip', type: 'button', text: 'Clear all', onclick: () => { POOLS.forEach(([k]) => { y[k] = []; }); save(); draw(); } })));
      }
      drawResults();
    };
    search.addEventListener('input', drawResults);
    draw();
    return h('div', { class: 'card stack' },
      sectionHead('Excluded moves', 'Search a move, then choose whether to ban it from all pools or only Level-up, TMs or Move Tutors.'),
      search, results, listBox);
  })();

  return { prematureEvosCard, difficultyPresetCard, incrementalDifficultyCard, hardLevelCapsCard, abilityCapsuleCard, gauntletCard, staticAndTradeCard, moveEditCard, movePpCard, excludedAbilitiesCard, excludedMovesCard, tmScopeCard, levelCard, shinyCard, lockeCard, eggCard, shopCard, npcGiftsCard, boostCard, statEditCard, evoCard, fullEvoCard, stoneCard, evoScaleCard, megaCard, earlyPlayerMegaCard, battleRulesCard, itemsCard };
}

// ------------------------------------------------------------------ view 4: run
function needsConsent() {
  const y = S.yao; const f = S.rom.features;
  return (y.shinyPercent > 0 && f.shiny.available) || (y.locke !== 'none' && f.lockeCenters.available)
    || (y.earlyPlayerMega && f.earlyPlayerMega?.available)
    || (y.hardLevelCaps && f.hardLevelCaps?.available);
}

function defaultOutputName() {
  const base = S.rom.path.split(/[\\/]/).pop().replace(/\.[^.]*$/, '');
  return base + ' randomized' + (S.rom.threeDs ? (S.run.threeDsFormat === 'cxi' ? '.cxi' : '') : '.' + S.rom.extension);
}

function renderRun() {
  const root = $('#view-run');
  root.replaceChildren();
  const g = S.rom; const y = S.yao;
  if (!S.run.output) {
    const dir = g.path.replace(/[\\/][^\\/]*$/, '');
    const sep = g.path.includes('\\') ? '\\' : '/';
    S.run.output = dir + sep + defaultOutputName();
  }
  S.run.nameHint = defaultOutputName();
  const outInput = h('input', { type: 'text', value: S.run.output, 'aria-label': 'Where to save', oninput: (e) => { S.run.output = e.target.value; } });
  // Changed (13/10/2026, web UI feedback): the seed is never empty. A fresh random one is shown every time this
  // screen loads (so what is shown is exactly what will be used), editable, with a dice button to roll another.
  const newSeed = () => String(Math.floor(Math.random() * 9e14) + 1e14);
  S.run.seed = newSeed();
  setTimeout(() => showPathEnd(outInput), 0);
  const seedInput = h('input', { type: 'text', value: S.run.seed, inputmode: 'numeric', 'aria-label': 'Seed', oninput: (e) => { S.run.seed = e.target.value; persist(); } });
    const rerollBtn = h('button', { class: 'btn', type: 'button', title: 'Roll a new random seed', 'aria-label': 'Roll a new random seed', style: { flex: 'none', padding: '0 12px' }, onclick: () => { S.run.seed = newSeed(); seedInput.value = S.run.seed; persist(); } }, icon('dice'));
  const toggle = (label, tipText, key) => {
    const i = h('input', { type: 'checkbox' }); i.checked = S.run[key];
    i.addEventListener('change', () => { S.run[key] = i.checked; persist(); });
    return h('div', { class: 'opt' }, h('div', { class: 'name' }, h('span', { class: 't', text: label }), infoButton(tipText)), h('label', { class: 'switch' }, i, h('span', { class: 'track' }), h('span', { class: 'thumb' })));
  };
  const skipped = [];
  if (y.shinyPercent > 0 && !g.features.shiny.available) skipped.push('Shiny chance');
  if (y.eggBox.count > 0 && !g.features.eggBox.available) skipped.push('Egg box');
  if (y.locke !== 'none' && !g.features.lockeCenters.available) skipped.push('Locke (Pokemon Center part)');

  const stats = h('div', { class: 'summary-grid' },
    h('div', { class: 'stat' }, h('div', { class: 'v', text: changedCount() }), h('div', { class: 'l', text: 'Randomizer options changed' })),
    h('div', { class: 'stat' }, h('div', { class: 'v', text: yaoCount() }), h('div', { class: 'l', text: 'Extras in use' })),
    h('div', { class: 'stat' }, h('div', { class: 'v', text: g.generation }), h('div', { class: 'l', text: 'Generation' })));
  const term = h('div', { class: 'terminal hidden', id: 'terminal', 'aria-live': 'polite' });
  const bar = h('div', { class: 'progress hidden', id: 'bar' }, h('i'));
  const result = h('div', { id: 'result' });
  const go_ = h('button', { class: 'btn primary big', id: 'goBtn', onclick: () => startRun(false) }, icon('play'), 'Randomize');
  root.append(
    h('h2', { text: 'Ready when you are' }),
    h('div', { class: 'muted', text: 'Your original game is never changed. A new file is written where you say.' }),
    h('div', { class: 'grid two', style: { marginTop: '16px' } },
      h('div', { class: 'card stack' },
        h('h3', { text: g.threeDs ? 'Save the randomized game in this folder' : 'Save the randomized game as' }),
        h('div', { class: 'row' }, outInput, h('button', { class: 'btn', style: { flex: 'none', whiteSpace: 'nowrap' }, onclick: () => nativeBrowse({ mode: 'folder', startDir: S.run.output.replace(/[\\/][^\\/]*$/, ''), title: 'Choose the folder to save the randomized game in', onPick: (p) => { const sep = p.includes('\\') ? '\\' : '/'; S.run.output = p.replace(/[\\/]+$/, '') + sep + defaultOutputName(); outInput.value = S.run.output; showPathEnd(outInput); } }) }, icon('folder'), 'Choose folder')),
        g.threeDs ? threeDsFormatPicker(outInput) : null,
        h('div', { class: 'faint', style: { fontSize: '13px' }, text: g.threeDs ? 'You can type just a name or a folder. The right extension or folder layout is added for you, and your original game is never replaced.' : 'You can type just a name. The right extension (.' + g.extension + ') is added for you, and your original game is never replaced.' }),
        h('div', null, h('label', { class: 'field', text: 'Seed' }), h('div', { class: 'row', style: { alignItems: 'stretch' } }, seedInput, rerollBtn)),
        toggle('Preview & reroll starters before randomizing', 'When starters are randomized, shows your rolled starter trio first so you can reroll until you like them before writing the ROM.', 'previewStarters'),
        (S.values.startersMod === 'UNCHANGED' || S.values.startersMod === 'CUSTOM')
          ? h('div', { class: 'notice', style: { fontSize: '13px' }, text: 'Starter preview is paused because Starters is set to Custom or Unchanged. Pick a Random mode in Pokemon -> Starters to preview & reroll.' })
          : null,
        toggle('Save a detailed log next to the game', 'The log lists everything that was randomized and the notes about the extras.', 'log'),
        toggle('Also write a guide to the randomized game (HTML)', 'A page with every change, spoiler-safe until you reveal it. It reveals the whole game, so it can be cheating if you compete against someone.', 'guide'),
      ),
      h('div', { class: 'card stack' }, h('h3', { text: 'Summary' }), stats,
        skipped.length ? h('div', { class: 'notice' }, h('span', { text: 'This game cannot take:' }), ' ', ...skipped.flatMap((label,i) => [i ? ', ' : '', h('span', { text: label })]), '. ', h('span', { text: 'Those are skipped.' })) : null,
        needsConsent() ? h('div', { class: 'notice note', text: 'You will be asked to accept the notice about code patches before the run.' }) : null,
        h('div', { class: 'row wrap', style: { marginTop: 'auto' } }, go_, h('button', { class: 'btn', onclick: () => go('rand'), text: '← Randomizer' }))),
    ),
    h('div', { class: 'stack', style: { marginTop: '18px' } }, bar, term, result),
  );
  if (S.job) pollJob(S.job, true);
}

function threeDsFormatPicker(outInput) {
  const mk = (value, title, text) => {
    const r = h('input', { type: 'radio', name: 'threeDsFormat', value });
    r.checked = (S.run.threeDsFormat || 'folder') === value;
    r.addEventListener('change', () => {
      S.run.threeDsFormat = value; persist();
      S.run.output = ''; renderRun();
    });
    return h('label', { class: 'opt', style: { cursor: 'pointer' } }, r, h('div', null, h('div', { class: 'name' }, h('span', { class: 't', text: title })), h('div', { class: 'faint', style: { fontSize: '13px' }, text })));
  };
  return h('div', { class: 'stack' },
    mk('folder', 'Luma3DS patch folder', 'Small. Needs the same game version installed, plus Luma3DS game patching on the console or the mods folder in Citra. Saved under luma/titles/<title id>.'),
    mk('cxi', 'Single .cxi game file', 'Big (about the size of the game). A standalone file you can install or load directly in an emulator.'));
}

async function startRun(overwrite, skipStarterPreview, starterOverride) {
  const g = S.rom;
  const startersRandomized = S.values.startersMod && S.values.startersMod !== 'UNCHANGED' && S.values.startersMod !== 'CUSTOM';
  if (!skipStarterPreview && S.run.previewStarters && startersRandomized && g && g.features && g.features.starters !== false) {
    let nonce = 0;
    const body = h('div', { class: 'stack', style: { gap: '10px' } }, h('div', { class: 'muted', text: 'Rolling starter trio…' }));
    let picked = [];
    const roll = async () => {
      body.replaceChildren(h('div', { class: 'rolling-pulse', style: { padding: '22px 0', textAlign: 'center' }, text: 'Rolling starter trio…' }));
      try {
        const [r] = await Promise.all([
          api('/api/preview-starters', { values: S.values, yao: cleanYao(), seed: S.run.seed, nonce }),
          new Promise((res) => setTimeout(res, 220)),
        ]);
        picked = r.starters || [];
        if (!picked.length) { body.replaceChildren(h('div', { class: 'muted', text: 'Starter preview is unavailable for this game.' })); return; }
        body.replaceChildren(
          h('div', { class: 'muted', style: { fontSize: '13.5px' }, text: 'Preview your randomized starter trio before saving the ROM. Reroll as many times as you like, or lock these three in.' }),
          h('div', { class: 'grid three' }, ...picked.map((st, idx) =>
            h('div', { class: 'card stack starter-card-roll', style: { gap: '4px', padding: '12px' } },
              h('div', { class: 'faint', style: { fontSize: '12px' }, text: 'Starter ' + (idx + 1) }),
              h('b', { 'data-no-i18n': true, text: st.name || ('#' + st.id) }),
              h('div', { class: 'faint', style: { fontSize: '12px' }, 'data-no-i18n': true, text: (st.types || []).join(' / ') + (st.bst ? ' · BST ' + st.bst : '') }),
              st.abilities && st.abilities.length ? h('div', { class: 'faint', style: { fontSize: '11.5px' }, 'data-no-i18n': true, text: st.abilities.join(', ') }) : null))));
      } catch (e) {
        body.replaceChildren(h('div', { class: 'notice', text: e.message }));
      }
    };
    openModal({
      title: 'Preview your starters',
      body,
      footer: (close) => [
        h('button', { class: 'btn ghost', type: 'button', text: 'Skip (randomize blind)', onclick: () => { close(); startRun(overwrite, true, null); } }),
        h('button', { class: 'btn', type: 'button', text: 'Reroll starters', onclick: () => { nonce++; roll(); } }),
        h('button', { class: 'btn primary', type: 'button', text: 'Keep these & Randomize', onclick: () => {
          const override = picked.length >= 3 ? picked.slice(0, 3).map((p) => p.id) : null;
          close();
          startRun(overwrite, true, override);
        } }),
      ],
    });
    roll();
    return;
  }
  if (needsConsent() && !S.run.consent) {
    const handle = openModal({
      title: 'Before changing the game\'s code',
      body: h('div', { class: 'stack' }, h('p', { 'data-no-i18n': true, text: I18N.lang === 'es' ? S.info.notices.codePatchEs : S.info.notices.codePatchEn }), h('details', null, h('summary', { class: 'muted', text: I18N.lang === 'es' ? 'English' : 'Español' }), h('p', { class: 'muted', 'data-no-i18n': true, text: I18N.lang === 'es' ? S.info.notices.codePatchEn : S.info.notices.codePatchEs }))),
      footer: (close) => [h('button', { class: 'btn ghost', text: 'Reject (run without these options)', onclick: () => { close(); S.run.consent = false; runNow(overwrite, false, starterOverride); } }), h('button', { class: 'btn primary', text: 'Accept and apply', onclick: () => { S.run.consent = true; close(); runNow(overwrite, true, starterOverride); } })],
    });
    return handle;
  }
  runNow(overwrite, S.run.consent, starterOverride);
}

async function runNow(overwrite, consent, starterOverride) {
  if (S.run.guide && !S.run.guideAck) {
    const handle = openModal({
      title: 'The guide reveals the whole game',
      body: h('div', { class: 'stack' }, h('p', { 'data-no-i18n': true, text: I18N.lang === 'es' ? S.info.notices.guideEs : S.info.notices.guideEn }), h('details', null, h('summary', { class: 'muted', text: I18N.lang === 'es' ? 'English' : 'Español' }), h('p', { class: 'muted', 'data-no-i18n': true, text: I18N.lang === 'es' ? S.info.notices.guideEn : S.info.notices.guideEs }))),
      footer: (close) => [h('button', { class: 'btn ghost', text: 'No guide', onclick: () => { close(); S.run.guide = false; persist(); runNow(overwrite, consent, starterOverride); } }), h('button', { class: 'btn primary', text: 'Yes, write the guide', onclick: () => { S.run.guideAck = true; close(); runNow(overwrite, consent, starterOverride); } })],
    });
    return;
  }
  const btn = $('#goBtn'); if (btn) btn.disabled = true;
  try {
    const r = await api('/api/run', { values: S.values, starterOverride: starterOverride || null, yao: cleanYao(), seed: S.run.seed, output: S.run.output, threeDsFormat: S.run.threeDsFormat || 'folder', guide: S.run.guide, saveLog: S.run.log, acceptCodePatches: consent, overwrite });
    S.job = { id: r.job, output: r.resolvedOutput || r.output, from: 0, howToUse: r.howToUse };
    if (r.outputWarnings && r.outputWarnings.length) r.outputWarnings.forEach((w) => addLine('WARNING: ' + w));
    $('#terminal').classList.remove('hidden'); $('#terminal').replaceChildren();
    $('#bar').classList.remove('hidden', 'done', 'fail');
    $('#result').replaceChildren();
    if (r.warnings && r.warnings.length) r.warnings.forEach((w) => addLine('WARNING: ' + w));
    pollJob(S.job, false);
  } catch (e) {
    if (btn) btn.disabled = false;
    if (e.data && e.data.exists) {
      openModal({ title: 'That file already exists', body: h('p', { text: e.data.exists }), footer: (close) => [h('button', { class: 'btn ghost', text: 'Cancel', onclick: close }), h('button', { class: 'btn danger', text: 'Replace it', onclick: () => { close(); startRun(true, true, starterOverride); } })] });
    } else toast(e.message, 'bad', 9000);
  }
}

function addLine(text) {
  const term = $('#terminal'); if (!term) return;
  const cls = /^ERROR|exception|Exception/.test(text) ? 'e' : /^WARNING|Warning/.test(text) ? 'w' : /Randomized successfully|written to/.test(text) ? 'g' : '';
  term.append(cls ? h('span', { class: cls, text: text + '\n' }) : document.createTextNode(text + '\n'));
  term.scrollTop = term.scrollHeight;
}

async function pollJob(job, resume) {
  if (resume) { const t = $('#terminal'); if (t) { t.classList.remove('hidden'); t.replaceChildren(); } job.from = 0; }
  const goBtn = $('#goBtn');
  for (;;) {
    let r;
    try { r = await api('/api/job?id=' + encodeURIComponent(job.id) + '&from=' + job.from); } catch (e) { toast(e.message, 'bad'); return; }
    r.lines.forEach((l) => { if (!/^\d+$/.test(l.trim())) addLine(l); });
    job.from = r.next;
    const bar = $('#bar');
    if (r.status !== 'running') {
      if (bar) { bar.classList.remove('hidden'); bar.classList.add(r.status === 'done' ? 'done' : 'fail'); }
      if (goBtn) goBtn.disabled = false;
      showResult(r, job);
      S.job = null;
      return;
    }
    await new Promise((res) => setTimeout(res, 800));
    if (S.view !== 'run' && !$('#terminal')) return;
  }
}

function showResult(r, job) {
  const box = $('#result'); if (!box) return;
  if (r.status === 'done') {
    if (r.seed) { S.run.seed = String(r.seed); persist(); }
    const spoilerBox = h('div', { class: 'stack', style: { gap: '10px', marginTop: '8px' } });
    if (r.spoilers) {
      let loadedData = null;
      const loadSpoilers = async () => {
        if (loadedData) return loadedData;
        const res = await fetch('/api/job/spoilers?id=' + encodeURIComponent(job.id), { headers: { 'X-YAO-Token': TOKEN } });
        if (!res.ok) throw new Error('Spoiler summary is not available.');
        loadedData = await res.json();
        return loadedData;
      };
      const startersSlot = h('div', { class: 'stack', style: { gap: '8px' } });
      const abilitiesSlot = h('div', { class: 'stack', style: { gap: '8px' } });
      let startersOpen = false;
      let abilitiesOpen = false;
      const revealStartersBtn = h('button', { class: 'btn', type: 'button', text: 'Step 1: Reveal starters' });
      const revealAbilitiesBtn = h('button', { class: 'btn', type: 'button', text: 'Step 2: Reveal standout abilities' });

      revealStartersBtn.onclick = async () => {
        if (startersOpen) {
          startersOpen = false;
          startersSlot.replaceChildren();
          revealStartersBtn.textContent = I18N.t('Step 1: Reveal starters');
          return;
        }
        try {
          const data = await loadSpoilers();
          const starters = data.starters || [];
          const grid = h('div', { class: 'grid three' }, ...starters.map((st, idx) =>
            h('div', { class: 'card stack starter-card-roll', style: { gap: '4px', padding: '12px' } },
              h('div', { class: 'faint', style: { fontSize: '12px' }, text: 'Starter ' + (idx + 1) }),
              h('b', { 'data-no-i18n': true, text: st.name || ('#' + st.id) }),
              h('div', { class: 'muted', style: { fontSize: '13px' }, 'data-no-i18n': true, text: (st.types || []).join(' / ') + (st.bst ? ' · BST ' + st.bst : '') }),
              st.abilities && st.abilities.length ? h('div', { class: 'faint', style: { fontSize: '12.5px' }, 'data-no-i18n': true, text: st.abilities.join(' / ') }) : null)));
          const rerollStartersBtn = h('button', { class: 'btn primary', type: 'button', text: 'Reroll starters only (keep everything else)', onclick: () => {
            if (r.seed) S.run.seed = String(r.seed);
            S.yao.starterReroll = (S.yao.starterReroll || 0) + 1;
            persist();
            startRun(true, true);
          } });
          startersSlot.replaceChildren(
            starters.length ? grid : h('div', { class: 'muted', text: 'No starters recorded for this game.' }),
            S.values.startersMod && S.values.startersMod !== 'UNCHANGED'
              ? h('div', { class: 'row wrap', style: { alignItems: 'center', gap: '10px' } }, rerollStartersBtn,
                  h('span', { class: 'faint', style: { fontSize: '12.5px' }, text: 'Re-rolls only the starter trio with the same seed so wilds, trainers, abilities and TMs stay identical.' }))
              : null);
          startersOpen = true;
          revealStartersBtn.textContent = I18N.t('Hide starters');
        } catch (e) { toast(e.message, 'bad'); }
      };

      revealAbilitiesBtn.onclick = async () => {
        if (abilitiesOpen) {
          abilitiesOpen = false;
          abilitiesSlot.replaceChildren();
          revealAbilitiesBtn.textContent = I18N.t('Step 2: Reveal standout abilities');
          return;
        }
        try {
          const data = await loadSpoilers();
          const list = data.standoutAbilities || [];
          if (!list.length) {
            abilitiesSlot.replaceChildren(h('div', { class: 'muted', text: 'No standout abilities found (or this generation has no abilities).' }));
          } else {
            abilitiesSlot.replaceChildren(...list.map((ab) =>
              h('div', { class: 'opt stacked', style: { padding: '8px 0' } },
                h('b', { 'data-no-i18n': true, text: ab.name }),
                h('div', { class: 'muted', style: { fontSize: '13px' }, 'data-no-i18n': true, text: (ab.species || []).join(', ') }))));
          }
          abilitiesOpen = true;
          revealAbilitiesBtn.textContent = I18N.t('Hide standout abilities');
        } catch (e) { toast(e.message, 'bad'); }
      };

      const peekDetails = h('details', { class: 'card stack', style: { background: 'transparent' } },
        h('summary', { style: { cursor: 'pointer', fontWeight: '600' }, text: 'Spoiler Peek (optional, hidden until clicked)' }),
        h('div', { class: 'stack', style: { gap: '10px', marginTop: '10px' } },
          h('div', { class: 'row wrap', style: { gap: '8px' } }, revealStartersBtn, revealAbilitiesBtn),
          startersSlot,
          abilitiesSlot));
      spoilerBox.append(peekDetails);
    }

    box.replaceChildren(h('div', { class: 'card stack' }, h('h2', { text: 'Done in ' + r.seconds + (r.seconds === 1 ? ' second' : ' seconds') }),
      h('div', { class: 'mono', style: { overflowWrap: 'anywhere' }, text: job.output }),
      r.sidecar ? h('div', { class: 'faint', style: { fontSize: '13px' }, text: 'Run preset saved next to the game (' + r.sidecar.split(/[\\/]/).pop() + '). Import it later with your base ROM to tweak settings mid-run without changing untouched sections.' }) : null,
      h('div', { class: 'row wrap' },
        h('button', { class: 'btn primary', onclick: () => openFolder(job.id), text: 'Go to the folder' }),
        h('button', { class: 'btn', onclick: () => { navigator.clipboard && navigator.clipboard.writeText(job.output).then(() => toast('Path copied.', 'ok')); }, text: 'Copy the path' }),
        h('button', { class: 'btn', onclick: () => { S.run.output = ''; S.run.seed = ''; S.yao.starterReroll = 0; persist(); renderRun(); }, text: 'Randomize again' }),
        h('button', { class: 'btn ghost', onclick: () => { S.rom = null; enableSteps(); go('game'); }, text: 'Choose another game' })),
      job.howToUse ? h('div', { class: 'faint', style: { fontSize: '13px' }, text: job.howToUse }) : null,
      spoilerBox));
    toast('Randomized successfully!', 'ok', 7000);
  } else if (r.status === 'cancelled') {
    box.replaceChildren(h('div', { class: 'notice', text: 'The run was cancelled.' }));
  } else {
    box.replaceChildren(h('div', { class: 'card stack' }, h('h2', { text: 'Something went wrong' }), h('div', { class: 'muted', text: 'The details are in the black box above. Nothing was written to your original game.' })));
  }
}

// Added (13/10/2026, web UI feedback): replaces the "Open the guide" button (a blob tab the browser kept blocking).
// The server opens the folder holding the game, the log and the guide in the OS file manager.
// Updated (14/10/2026): shows a brief toast with the resolved path so the user can confirm where it opened.
async function openFolder(id) {
  try {
    const r = await api('/api/job/open-folder', { id });
    if (r && r.path) toast('Opened: ' + r.path, 'ok', 4000);
  } catch (e) { toast(e.message, 'bad', 8000); }
}

async function openGuide(id) {
  // Fixed (13/10/2026, web UI feedback): window.open() called after an await is no longer "a direct result of a
  // click" as far as most browsers are concerned, so it was silently popup-blocked (or opened a dead blank tab)
  // instead of the guide. Opening the tab synchronously, inside the click handler, and only navigating it once
  // the fetch resolves keeps it within that same trusted click, so it is never blocked.
  const tab = window.open('', '_blank');
  try {
    const res = await fetch('/api/job/guide?id=' + encodeURIComponent(id), { headers: { 'X-YAO-Token': TOKEN } });
    if (!res.ok) throw new Error('The guide is not available.');
    const blob = new Blob([await res.text()], { type: 'text/html' });
    const url = URL.createObjectURL(blob);
    if (tab) { tab.location.replace(url); } else { window.open(url, '_blank'); }
  } catch (e) {
    if (tab) tab.close();
    toast(e.message, 'bad');
  }
}

// ------------------------------------------------------------------ start
async function boot() {
  initEffects();
  $('#themeBtn').addEventListener('click', () => {
    const light = document.documentElement.dataset.theme !== 'light';
    document.documentElement.dataset.theme = light ? 'light' : 'dark';
    safeStorage('set', 'yao.theme', light ? 'light' : 'dark');
  });
  const savedTheme = safeStorage('get', 'yao.theme');
  if (savedTheme === 'light') document.documentElement.dataset.theme = 'light';
  $$('#steps button').forEach((b) => b.addEventListener('click', () => { if (!b.disabled) go(b.dataset.view); }));
  try {
    S.info = await api('/api/info');
    $('#version').textContent = 'based on FVX ' + S.info.version;
    if (S.info.rom) {
      // the page was reloaded while a game was loaded: take it up again
      const path = S.info.rom.path; S.rom = null;
      await loadRom(path);
      return;
    }
  } catch (e) {
    toast(e.message, 'bad', 12000);
  }
  enableSteps();
  renderGame();
}
boot();
