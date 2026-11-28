/* i18n.js - English and Spanish for the web interface (added 15/10/2026, v1.1.0).
 *
 * The interface is written in English. This file translates what is on screen by looking every text up in
 * i18n-es.json (exact English text -> Spanish; entries with {0}, {1}... stand for numbers or names inside a
 * sentence). It translates text nodes, a few attributes (placeholder, title, aria-label, alt) and tooltips, and keeps
 * working for everything the interface draws later by watching the page. Anything without a Spanish entry stays in
 * English, so a missing translation never breaks the page. Names that come from the game (Pokemon, moves, items,
 * trainers) are never in the dictionary, so they always show as the ROM has them.
 */
(function () {
  const KEY = 'yao.lang';
  const ATTRS = ['placeholder', 'title', 'aria-label', 'alt'];
  let lang = 'en';
  try { lang = localStorage.getItem(KEY) || ''; } catch (e) { lang = ''; }
  if (lang !== 'en' && lang !== 'es') lang = (navigator.language || 'en').toLowerCase().startsWith('es') ? 'es' : 'en';

  const exact = new Map();
  const patterns = [];
  const textRec = new WeakMap();   // text node -> { en, shown }
  const attrRec = new WeakMap();   // element -> { attr: { en, shown } }
  const missing = new Set();

  function compile(dict) {
    exact.clear(); patterns.length = 0;
    for (const [en, es] of Object.entries(dict)) {
      if (en.startsWith('_')) continue;
      if (/\{\d+\}/.test(en)) {
        const order = [];
        const src = en.split(/(\{\d+\})/).map(part => {
          const placeholder = part.match(/^\{(\d+)\}$/);
          if (placeholder) { order.push(Number(placeholder[1])); return '(.*?)'; }
          return part.replace(/[.*+?^$()|[\]\\]/g, '\\$&');
        }).join('');
        patterns.push({ re: new RegExp('^' + src + '$', 's'), es, order });
      } else exact.set(en, es);
    }
    // longest literal first, so a specific sentence wins over a generic one
    patterns.sort((a, b) => b.re.source.length - a.re.source.length);
  }

  function tr(en) {
    if (lang !== 'es') return en;
    const lead = en.match(/^\s*/)[0], trail = en.match(/\s*$/)[0];
    const core = en.trim();
    if (!core) return en;
    let hit = exact.get(core);
    if (hit === undefined) {
      for (const p of patterns) {
        const m = core.match(p.re);
        if (m) { hit = p.es.replace(/\{(\d+)\}/g, (x, n) => { const i = p.order.indexOf(Number(n)); return i >= 0 ? m[i + 1] : x; }); break; }
      }
    }
    if (hit === undefined) { if (/[A-Za-z]{3}/.test(core)) missing.add(core); return en; }
    return lead + hit + trail;
  }

  function skip(node) {
    for (let el = node.nodeType === 1 ? node : node.parentElement; el; el = el.parentElement) {
      const tag = el.tagName;
      if (tag === 'SCRIPT' || tag === 'STYLE' || tag === 'TEXTAREA' || tag === 'CODE' || tag === 'PRE') return true;
      if (el.hasAttribute && el.hasAttribute('data-no-i18n')) return true;
    }
    return false;
  }

  function doText(node) {
    if (skip(node)) return;
    const cur = node.nodeValue;
    const rec = textRec.get(node);
    if (rec && cur === rec.shown) return;
    const shown = tr(cur);
    textRec.set(node, { en: cur, shown });
    if (shown !== cur) node.nodeValue = shown;
  }

  function doAttr(el, attr) {
    if (!el.hasAttribute(attr) || skip(el)) return;
    const cur = el.getAttribute(attr);
    const recs = attrRec.get(el) || {};
    const rec = recs[attr];
    if (rec && cur === rec.shown) return;
    const shown = tr(cur);
    recs[attr] = { en: cur, shown };
    attrRec.set(el, recs);
    if (shown !== cur) el.setAttribute(attr, shown);
  }

  function walk(root) {
    if (root.nodeType === 3) { doText(root); return; }
    if (root.nodeType !== 1) return;
    if (skip(root)) return;
    for (const a of ATTRS) doAttr(root, a);
    const w = document.createTreeWalker(root, NodeFilter.SHOW_TEXT | NodeFilter.SHOW_ELEMENT);
    let n = w.nextNode();
    while (n) {
      if (n.nodeType === 3) doText(n); else for (const a of ATTRS) doAttr(n, a);
      n = w.nextNode();
    }
  }

  // switching language: every node we ever saw is re-set from its stored English text
  function retranslateAll() {
    const w = document.createTreeWalker(document.body, NodeFilter.SHOW_TEXT | NodeFilter.SHOW_ELEMENT);
    let n = w.nextNode();
    while (n) {
      if (n.nodeType === 3) {
        const rec = textRec.get(n);
        if (rec && n.nodeValue === rec.shown) { const shown = tr(rec.en); rec.shown = shown; if (n.nodeValue !== shown) n.nodeValue = shown; }
        else doText(n);
      } else {
        const recs = attrRec.get(n);
        for (const a of ATTRS) {
          const rec = recs && recs[a];
          if (rec && n.getAttribute(a) === rec.shown) { const shown = tr(rec.en); rec.shown = shown; n.setAttribute(a, shown); }
          else doAttr(n, a);
        }
      }
      n = w.nextNode();
    }
    document.documentElement.lang = lang;
    document.title = tr('Pokemon Randomizer YAO');
    const btn = document.getElementById('langBtn');
    if (btn) { btn.textContent = lang === 'es' ? 'ES' : 'EN'; btn.setAttribute('aria-label', lang === 'es' ? 'Idioma: español. Pulsa para cambiar a inglés' : 'Language: English. Press to switch to Spanish'); }
  }

  let observer = null;
  function startObserver() {
    if (observer) return;
    observer = new MutationObserver((muts) => {
      for (const m of muts) {
        if (m.type === 'childList') m.addedNodes.forEach(walk);
        else if (m.type === 'characterData') doText(m.target);
        else if (m.type === 'attributes') doAttr(m.target, m.attributeName);
      }
    });
    observer.observe(document.body, { childList: true, subtree: true, characterData: true, attributes: true, attributeFilter: ATTRS });
  }

  function setLang(next) {
    lang = next === 'es' ? 'es' : 'en';
    try { localStorage.setItem(KEY, lang); } catch (e) { /* the choice just is not remembered */ }
    retranslateAll();
    window.dispatchEvent(new CustomEvent('yao-lang', { detail: lang }));
  }

  window.I18N = {
    get lang() { return lang; },
    t: (s) => (typeof s === 'string' ? tr(s) : s),
    setLang,
    missing: () => Array.from(missing),
    loaded: false,
  };

  function init() {
    const btn = document.getElementById('langBtn');
    if (btn) btn.addEventListener('click', () => setLang(lang === 'es' ? 'en' : 'es'));
    fetch('i18n-es.json').then((r) => (r.ok ? r.json() : {})).catch(() => ({})).then((dict) => {
      compile(dict); window.I18N.loaded = true;
      startObserver(); walk(document.body); retranslateAll();
    });
  }
  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', init); else init();
})();
