const TABS = [
  { id: 'EPORNER', label: 'EPORNER', safe: false, poster: false },
  { id: 'PREMIUM', label: 'PREMIUM PORN', safe: false, poster: false },
  { id: 'VIDEOS', label: 'VIDEOS', safe: false, poster: false },
  { id: 'HENTAI', label: 'HENTAI', safe: false, poster: false },
  { id: 'MANGA', label: 'MANGA', safe: true, poster: true },
  { id: 'DOUJIN', label: 'DOUJIN', safe: false, poster: true },
];

const EPORNER_CATS = ['all', 'big boobs', 'ebony', 'asian', 'milf', 'lesbian', 'pov', 'anal', '4k', 'hentai'];
const PREMIUM_CATS = [
  ['ALL', '4k'], ['BRAZZERS', 'brazzers'], ['NAUGHTY AMERICA', 'naughty america'],
  ['BLACKED', 'blacked'], ['TUSHY', 'tushy'], ['VIXEN', 'vixen'],
  ['BIG BOOBS', 'big boobs'], ['BLACK SKIN', 'ebony'], ['ASIAN', 'asian'], ['MILF', 'milf'],
];
const MANGA_FILTERS = [['ALL', ''], ['MANGA', 'JP'], ['MANHWA', 'KR'], ['MANHUA', 'CN']];
const DOUJIN_TAGS = [
  ['ALL', 'comic'], ['LARGE BREASTS', 'large_breasts'], ['DARK SKIN', 'dark_skin'],
  ['FULL COLOR', 'full_color'], ['UNCENSORED', 'uncensored'], ['MILF', 'milf'],
  ['AHEGAO', 'ahegao'], ['TRANSLATED', 'translated'], ['YURI', 'yuri'],
];

const state = {
  tab: 'EPORNER',
  safeMode: localStorage.getItem('cyrozen_web_safe') === '1',
  theme: localStorage.getItem('cyrozen_site_theme') || 'dark',
  searchOpen: false,
  query: '',
  filter: '',
  sort: 'most-popular',
  page: 1,
  items: [],
  bookmarks: JSON.parse(localStorage.getItem('cyrozen_web_bookmarks') || '[]'),
};

function applyTheme() {
  document.documentElement.setAttribute('data-theme', state.theme);
  localStorage.setItem('cyrozen_site_theme', state.theme);
}

function saveBookmarks() {
  localStorage.setItem('cyrozen_web_bookmarks', JSON.stringify(state.bookmarks));
}

async function fetchJson(url, options = {}) {
  const res = await fetch(url, { ...options, signal: AbortSignal.timeout(10000) });
  if (!res.ok) throw new Error(`HTTP ${res.status}`);
  return res.json();
}

function renderDock() {
  const visible = state.safeMode ? TABS.filter(t => t.safe) : TABS;
  if (!visible.some(t => t.id === state.tab)) state.tab = visible[0].id;
  const dock = document.getElementById('bottomDock');
  dock.innerHTML = visible
    .map(t => `<button class="nav-item ${t.id === state.tab ? 'active' : ''}" data-tab="${t.id}"><span>${t.label}</span><span class="nav-pill"></span></button>`)
    .join('');
  dock.querySelectorAll('button[data-tab]').forEach(btn => {
    btn.onclick = () => {
      state.tab = btn.dataset.tab;
      state.filter = '';
      state.page = 1;
      loadFeed(true);
    };
  });
}

function renderChips() {
  const p = document.getElementById('primaryChips');
  const s = document.getElementById('secondaryChips');
  p.innerHTML = '';
  s.innerHTML = '';

  if (state.tab === 'EPORNER' || state.tab === 'PREMIUM' || state.tab === 'VIDEOS' || state.tab === 'HENTAI') {
    [['POPULAR', 'most-popular'], ['HOT', 'top-weekly'], ['RATED', 'top-rated'], ['NEW', 'latest']].forEach(([lbl, val]) => {
      p.appendChild(makeChip(lbl, state.sort === val, () => { state.sort = val; loadFeed(true); }));
    });
  }

  if (state.tab === 'EPORNER') {
    EPORNER_CATS.forEach(cat => {
      const active = (state.filter || 'all') === cat && !state.query;
      s.appendChild(makeChip(cat.toUpperCase(), active, () => { state.query = ''; state.filter = cat; loadFeed(true); }));
    });
  } else if (state.tab === 'PREMIUM') {
    PREMIUM_CATS.forEach(([lbl, val]) => {
      const active = (state.filter || '4k') === val && !state.query;
      s.appendChild(makeChip(lbl, active, () => { state.query = ''; state.filter = val; loadFeed(true); }));
    });
  } else if (state.tab === 'VIDEOS') {
    ['trending', 'big boobs', 'ebony', 'asian', 'milf', 'lesbian', 'pov', 'anal'].forEach(tag => {
      s.appendChild(makeChip(tag.toUpperCase(), (state.filter || 'trending') === tag && !state.query, () => { state.query = ''; state.filter = tag; loadFeed(true); }));
    });
  } else if (state.tab === 'HENTAI') {
    ['hentai', 'uncensored hentai', '3d hentai', 'ahegao', 'dark skin hentai', 'milf hentai', 'futanari'].forEach(tag => {
      s.appendChild(makeChip(tag.toUpperCase(), (state.filter || 'hentai') === tag && !state.query, () => { state.query = ''; state.filter = tag; loadFeed(true); }));
    });
  } else if (state.tab === 'MANGA') {
    MANGA_FILTERS.forEach(([lbl, val]) => {
      p.appendChild(makeChip(lbl, state.filter === val, () => { state.filter = val; loadFeed(true); }));
    });
    ['Action', 'Romance', 'Fantasy', 'Comedy', 'Drama', 'Horror', 'Sci-Fi'].forEach(g => {
      s.appendChild(makeChip(g.toUpperCase(), state.query === g, () => { state.query = state.query === g ? '' : g; loadFeed(true); }));
    });
  } else if (state.tab === 'DOUJIN') {
    DOUJIN_TAGS.forEach(([lbl, val]) => {
      const active = (state.filter || 'comic') === val && !state.query;
      p.appendChild(makeChip(lbl, active, () => { state.query = ''; state.filter = val; loadFeed(true); }));
    });
  }
}

function makeChip(label, active, onClick) {
  const el = document.createElement('button');
  el.className = `chip ${active ? 'active' : ''}`;
  el.textContent = label;
  el.onclick = onClick;
  return el;
}

async function fetchEporner(query, order, page) {
  const q = encodeURIComponent(query || 'all');
  const data = await fetchJson(`https://www.eporner.com/api/v2/video/search/?query=${q}&per_page=40&page=${page}&thumbsize=medium&order=${order}&gay=1&lq=1&format=json`);
  return (data.videos || []).map(v => ({
    kind: 'eporner',
    id: v.id,
    title: v.title,
    thumb: v.default_thumb?.src || '',
    badge: v.length_min || '',
    meta: `${Number(v.views || 0).toLocaleString()} views`,
    url: v.url,
    embed: v.embed || `https://www.eporner.com/embed/${v.id}/`,
  }));
}

async function loadFeed(reset) {
  renderDock();
  renderChips();
  const grid = document.getElementById('mediaGrid');
  const status = document.getElementById('statusBox');
  const loadWrap = document.getElementById('loadMoreWrap');
  const tabMeta = TABS.find(t => t.id === state.tab);
  grid.classList.toggle('poster', !!tabMeta?.poster);

  if (reset) {
    state.page = 1;
    state.items = [];
    grid.innerHTML = '';
    loadWrap.hidden = true;
    status.hidden = false;
    status.textContent = `LOADING ${tabMeta.label}...`;
  }

  try {
    let list = [];
    const order = ['most-popular', 'top-weekly', 'top-rated', 'latest'].includes(state.sort) ? state.sort : 'most-popular';

    if (state.tab === 'EPORNER') {
      list = await fetchEporner(state.query || state.filter || 'all', order, state.page);
    } else if (state.tab === 'PREMIUM') {
      list = await fetchEporner(state.query || state.filter || '4k', order, state.page);
    } else if (state.tab === 'VIDEOS') {
      const f = state.filter === 'trending' ? 'all' : (state.filter || 'all');
      list = await fetchEporner(state.query || f, order, state.page);
    } else if (state.tab === 'HENTAI') {
      const q = state.query ? `hentai ${state.query}` : (state.filter || 'hentai');
      list = await fetchEporner(q, order, state.page);
    } else if (state.tab === 'MANGA') {
      const gql = `
        query ($page: Int, $search: String, $country: CountryCode, $isAdult: Boolean) {
          Page(page: $page, perPage: 24) {
            media(type: MANGA, sort: POPULARITY_DESC, search: $search, countryOfOrigin: $country, isAdult: $isAdult) {
              id
              countryOfOrigin
              status
              chapters
              description(asHtml: false)
              genres
              title { english romaji }
              coverImage { large }
              siteUrl
            }
          }
        }`;
      const vars = {
        page: state.page,
        search: state.query || undefined,
        country: state.filter || undefined,
        isAdult: state.safeMode ? false : undefined,
      };
      const data = await fetchJson('https://graphql.anilist.co', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
        body: JSON.stringify({ query: gql, variables: vars }),
      });
      list = (data.data?.Page?.media || []).map(m => ({
        kind: 'manga',
        id: m.id,
        title: m.title?.english || m.title?.romaji || 'Untitled',
        thumb: m.coverImage?.large || '',
        topBadge: m.countryOfOrigin === 'KR' ? 'MANHWA' : m.countryOfOrigin === 'CN' ? 'MANHUA' : 'MANGA',
        badge: (m.status || '').replace('_', ' '),
        meta: (m.genres || []).slice(0, 3).join(' · '),
        description: (m.description || '').replace(/<[^>]+>/g, ''),
        siteUrl: m.siteUrl,
      }));
    } else if (state.tab === 'DOUJIN') {
      const rawTag = (state.query || state.filter || 'comic').trim().toLowerCase().replace(/\s+/g, '_');
      const tags = rawTag === 'comic' ? 'comic' : `${rawTag} rating:explicit`;
      const posts = await fetchJson(`https://danbooru.donmai.us/posts.json?limit=24&page=${state.page}&tags=${encodeURIComponent(tags)}`);
      list = (posts || [])
        .filter(p => p.file_url || p.large_file_url || p.preview_file_url)
        .map(p => ({
          kind: 'doujin',
          id: p.id,
          title: (p.tag_string_character || p.tag_string_copyright || p.tag_string_general || `#${p.id}`).replace(/_/g, ' ').slice(0, 60),
          thumb: p.preview_file_url || p.large_file_url || p.file_url,
          fullUrl: p.large_file_url || p.file_url,
          topBadge: `#${p.id}`,
          badge: (p.file_ext || 'IMG').toUpperCase(),
          meta: (p.tag_string_artist || '').replace(/_/g, ' '),
        }));
    }

    state.items = reset ? list : state.items.concat(list);
    status.hidden = state.items.length > 0;
    if (!state.items.length) status.textContent = 'NO RESULTS FOUND';
    renderCards(list, !reset);
    loadWrap.hidden = list.length === 0;
  } catch (err) {
    if (reset) {
      status.hidden = false;
      status.textContent = `ERROR: ${err.message}`;
    }
  }
}

function renderCards(items, append) {
  const grid = document.getElementById('mediaGrid');
  if (!append) grid.innerHTML = '';
  items.forEach(item => {
    const card = document.createElement('div');
    card.className = 'media-card';
    card.innerHTML = `
      <div class="media-thumb">
        ${item.thumb ? `<img loading="lazy" src="${item.thumb}" alt="" />` : ''}
        ${item.topBadge ? `<span class="badge-tl">${item.topBadge}</span>` : ''}
        ${item.badge ? `<span class="badge-br">${item.badge}</span>` : ''}
      </div>
      <div class="media-info">
        <div class="media-title">${escapeHtml(item.title)}</div>
        ${item.meta ? `<div class="media-meta">${escapeHtml(item.meta)}</div>` : ''}
      </div>
    `;
    card.onclick = () => openItem(item);
    grid.appendChild(card);
  });
}

function openItem(item) {
  const backdrop = document.getElementById('modalBackdrop');
  const titleEl = document.getElementById('modalTitle');
  const actionsEl = document.getElementById('modalActions');
  const bodyEl = document.getElementById('modalBody');

  backdrop.hidden = false;
  titleEl.textContent = item.title;
  actionsEl.innerHTML = '';

  const bmBtn = document.createElement('button');
  bmBtn.className = 'chip';
  const isBm = () => state.bookmarks.some(b => b.id === item.id && b.kind === item.kind);
  bmBtn.textContent = isBm() ? 'SAVED' : 'SAVE';
  bmBtn.onclick = () => {
    if (isBm()) state.bookmarks = state.bookmarks.filter(b => !(b.id === item.id && b.kind === item.kind));
    else state.bookmarks.unshift(item);
    saveBookmarks();
    bmBtn.textContent = isBm() ? 'SAVED' : 'SAVE';
  };
  actionsEl.appendChild(bmBtn);

  if (item.kind === 'eporner') {
    const embedUrl = item.embed || `https://www.eporner.com/embed/${item.id}/`;
    bodyEl.innerHTML = `
      <iframe class="video-player" style="height:56vh;border:none;" src="${embedUrl}" allow="autoplay; fullscreen; picture-in-picture" allowfullscreen></iframe>
      <div class="chip-row">
        <a class="chip active" href="${item.url}" target="_blank" rel="noopener">OPEN FULL PAGE</a>
      </div>
    `;
  } else if (item.kind === 'manga') {
    const qTitle = encodeURIComponent(item.title);
    bodyEl.innerHTML = `
      <div style="display:flex;gap:14px;align-items:flex-start;">
        ${item.thumb ? `<img src="${item.thumb}" style="width:110px;border-radius:10px;border:1px solid var(--border);" />` : ''}
        <div>
          <div style="font-family:'Doto',monospace;font-weight:900;font-size:15px;">${escapeHtml(item.title)}</div>
          <div style="font-size:11px;color:var(--accent);margin:6px 0;">${escapeHtml(item.topBadge)} · ${escapeHtml(item.badge)}</div>
          <div style="font-size:11px;color:var(--muted);">${escapeHtml(item.meta)}</div>
        </div>
      </div>
      ${item.description ? `<p style="font-size:12px;color:var(--muted);line-height:1.5;">${escapeHtml(item.description)}</p>` : ''}
      <div class="chip-row">
        <a class="btn-primary" href="https://mangadex.org/titles?q=${qTitle}" target="_blank" rel="noopener">READ ON MANGADEX</a>
        <a class="btn-outline" href="${item.siteUrl || `https://anilist.co/manga/${item.id}`}" target="_blank" rel="noopener">ANILIST INFO</a>
      </div>
    `;
  } else if (item.kind === 'doujin') {
    bodyEl.innerHTML = `
      <div class="reader-pages">
        <img src="${item.fullUrl || item.thumb}" alt="" />
      </div>
      <div class="chip-row">
        <a class="chip active" href="${item.fullUrl || item.thumb}" target="_blank" rel="noopener">OPEN FULL IMAGE</a>
        <a class="chip" href="https://danbooru.donmai.us/posts/${item.id}" target="_blank" rel="noopener">VIEW POST #${item.id}</a>
      </div>
    `;
  }
}

function openSavedModal() {
  const backdrop = document.getElementById('modalBackdrop');
  const titleEl = document.getElementById('modalTitle');
  const bodyEl = document.getElementById('modalBody');
  document.getElementById('modalActions').innerHTML = '';
  backdrop.hidden = false;
  titleEl.textContent = `SAVED (${state.bookmarks.length})`;
  if (!state.bookmarks.length) {
    bodyEl.innerHTML = '<div class="status-box">NO SAVED ITEMS YET</div>';
    return;
  }
  bodyEl.innerHTML = '';
  state.bookmarks.forEach(bm => {
    const row = document.createElement('div');
    row.className = 'chapter-row';
    row.innerHTML = `<span>[${bm.kind.toUpperCase()}] ${escapeHtml(bm.title)}</span><span>OPEN</span>`;
    row.onclick = () => openItem(bm);
    bodyEl.appendChild(row);
  });
}

function escapeHtml(s) {
  return String(s || '').replace(/[&<>"']/g, m => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[m]));
}

applyTheme();
document.getElementById('safeBadge').hidden = !state.safeMode;
document.getElementById('brandDot').classList.toggle('safe', state.safeMode);

document.getElementById('themeToggle').onclick = () => {
  state.theme = state.theme === 'dark' ? 'light' : 'dark';
  applyTheme();
};
document.getElementById('safeToggle').onclick = () => {
  state.safeMode = !state.safeMode;
  localStorage.setItem('cyrozen_web_safe', state.safeMode ? '1' : '0');
  document.getElementById('safeBadge').hidden = !state.safeMode;
  document.getElementById('brandDot').classList.toggle('safe', state.safeMode);
  loadFeed(true);
};
document.getElementById('searchToggle').onclick = () => {
  state.searchOpen = !state.searchOpen;
  document.getElementById('searchWrap').hidden = !state.searchOpen;
};
document.getElementById('searchInput').addEventListener('keydown', e => {
  if (e.key === 'Enter') {
    state.query = e.target.value.trim();
    loadFeed(true);
  }
});
document.getElementById('searchClear').onclick = () => {
  document.getElementById('searchInput').value = '';
  state.query = '';
  loadFeed(true);
};
document.getElementById('savedToggle').onclick = openSavedModal;
document.getElementById('modalClose').onclick = () => {
  document.getElementById('modalBackdrop').hidden = true;
  document.getElementById('modalBody').innerHTML = '';
};
document.getElementById('loadMoreBtn').onclick = () => {
  state.page += 1;
  loadFeed(false);
};

loadFeed(true);
