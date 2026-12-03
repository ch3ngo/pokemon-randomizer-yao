/* Pokemon Randomizer YAO Wiki - Theme toggle, Command Palette search, in-page filter, and mobile drawer. */
(function () {
  const root = document.documentElement;
  const saved = localStorage.getItem('yao.wiki.theme');
  if (saved === 'light' || saved === 'dark') root.setAttribute('data-theme', saved);

  window.addEventListener('DOMContentLoaded', () => {
    const isEs = document.documentElement.lang === 'es';

    // Theme toggle
    const themeBtn = document.getElementById('theme-btn');
    if (themeBtn) {
      const sync = () => {
        const light = root.getAttribute('data-theme') === 'light';
        themeBtn.textContent = light ? (isEs ? 'Oscuro' : 'Dark') : (isEs ? 'Claro' : 'Light');
      };
      sync();
      themeBtn.addEventListener('click', () => {
        const next = root.getAttribute('data-theme') === 'light' ? 'dark' : 'light';
        root.setAttribute('data-theme', next);
        localStorage.setItem('yao.wiki.theme', next);
        sync();
      });
    }

    // Preserve #hash when switching languages
    const langBtn = document.getElementById('lang-btn');
    if (langBtn && window.location.hash) {
      langBtn.href = langBtn.getAttribute('href') + window.location.hash;
    }

    // Mobile sidebar drawer
    const menuBtn = document.getElementById('menu-btn');
    const sidebar = document.getElementById('sidebar');
    if (menuBtn && sidebar) {
      menuBtn.addEventListener('click', () => sidebar.classList.toggle('open'));
      document.addEventListener('click', (e) => {
        if (sidebar.classList.contains('open') && !sidebar.contains(e.target) && !menuBtn.contains(e.target)) {
          sidebar.classList.remove('open');
        }
      });
    }

    // In-page options filter (on Options Reference pages)
    const filterInput = document.getElementById('opt-filter');
    const filterCount = document.getElementById('opt-filter-count');
    if (filterInput) {
      const cards = Array.from(document.querySelectorAll('.opt-card'));
      const update = () => {
        const q = filterInput.value.trim().toLowerCase();
        let shown = 0;
        cards.forEach((c) => {
          const match = !q || c.textContent.toLowerCase().includes(q) || (c.id || '').toLowerCase().includes(q);
          c.style.display = match ? '' : 'none';
          if (match) shown++;
        });
        if (filterCount) {
          filterCount.textContent = shown + ' / ' + cards.length;
        }
      };
      filterInput.addEventListener('input', update);
      update();
    }

    // Command Palette search modal
    const trigger = document.getElementById('search-trigger');
    const backdrop = document.getElementById('cmd-backdrop');
    const cmdInput = document.getElementById('cmd-input');
    const cmdList = document.getElementById('cmd-list');
    const indexUrl = document.body.dataset.searchIndex;
    const basePrefix = document.body.dataset.base || '';
    let indexData = null;

    async function loadIndex() {
      if (indexData) return indexData;
      try {
        const res = await fetch(indexUrl);
        indexData = await res.json();
      } catch (e) {
        indexData = [];
      }
      return indexData;
    }

    function openSearch() {
      if (!backdrop) return;
      backdrop.classList.add('open');
      cmdInput.value = '';
      renderResults('');
      setTimeout(() => cmdInput.focus(), 20);
      loadIndex();
    }

    function closeSearch() {
      if (backdrop) backdrop.classList.remove('open');
    }

    async function renderResults(raw) {
      const q = raw.trim().toLowerCase();
      const items = await loadIndex();
      if (!q) {
        const featured = items.slice(0, 8);
        cmdList.innerHTML = featured.map((it) => itemHtml(it)).join('');
        return;
      }
      const terms = q.split(/\s+/).filter(Boolean);
      const matches = items
        .map((it) => {
          const hay = (it.title + ' ' + (it.key || '') + ' ' + it.section + ' ' + it.text).toLowerCase();
          if (!terms.every((t) => hay.includes(t))) return null;
          let score = 0;
          if (it.title.toLowerCase().includes(q)) score += 10;
          if (it.key && it.key.toLowerCase().includes(q)) score += 14;
          return { it, score };
        })
        .filter(Boolean)
        .sort((a, b) => b.score - a.score)
        .slice(0, 18);

      if (!matches.length) {
        cmdList.innerHTML = '<div class="cmd-empty">' + (isEs ? 'No se encontraron paginas ni opciones.' : 'No matching pages or options.') + '</div>';
      } else {
        cmdList.innerHTML = matches.map(({ it }) => itemHtml(it)).join('');
      }
    }

    function escHtml(s) {
      return String(s || '').replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
    }

    function itemHtml(it) {
      const href = basePrefix + it.url;
      const badge = it.key ? '#' + it.key : it.section;
      return '<a class="cmd-item" href="' + escHtml(href) + '"><div class="cmd-item-top"><span>' + escHtml(it.title) +
        '</span><span class="cmd-item-badge">' + escHtml(badge) + '</span></div><div class="cmd-item-snip">' + escHtml(it.snippet) + '</div></a>';
    }

    if (trigger && backdrop && cmdInput) {
      trigger.addEventListener('click', openSearch);
      backdrop.addEventListener('click', (e) => { if (e.target === backdrop) closeSearch(); });
      cmdInput.addEventListener('input', () => renderResults(cmdInput.value));
      document.addEventListener('keydown', (e) => {
        if (((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') ||
            (e.key === '/' && document.activeElement.tagName !== 'INPUT' && document.activeElement.tagName !== 'TEXTAREA')) {
          e.preventDefault();
          openSearch();
        } else if (e.key === 'Escape') {
          closeSearch();
        }
      });
    }
  });
})();
