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
  ['ALL', ''], ['BIG BOOBS', 'big-tits'], ['BLACK SKIN', 'ebony'], ['ASIAN', 'asian'],
  ['MILF', 'milf'], ['BRAZZERS', 'site:brazzers2'], ['NAUGHTY AMERICA', 'site:naughty-america'],
  ['BLACKED', 'site:blacked'], ['4K', '4k'],
];
const MANGA_FILTERS = [['ALL', ''], ['MANGA', 'ja'], ['MANHWA', 'ko'], ['MANHUA', 'zh']];
const DOUJIN_TAGS = [
  ['ALL', ''], ['LARGE BREASTS', 'tag:"big breasts"'], ['DARK SKIN', 'tag:"dark skin"'],
  ['FULL COLOR', 'tag:"full color"'], ['UNCENSORED', 'tag:uncensored'], ['MILF', 'tag:milf'],
  ['AHEGAO', 'tag:ahegao'], ['ENGLISH', 'language:english'],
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

async function fetchSmart(url, expectJson = false) {
  const attempts = [
    url,
    `https://corsproxy.io/?url=${encodeURIComponent(url)}`,
    `https://api.allorigins.win/raw?url=${encodeURIComponent(url)}`,
  ];
  let lastErr = null;
  for (const target of attempts) {
    try {
      const res = await fetch(target);
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      const text = await res.text();
      if (expectJson) return JSON.parse(text);
      return text;
    } catch (e) {
      lastErr = e;
    }
  }
  throw lastErr || new Error('Network error');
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

  if (state.tab === 'EPORNER') {
    [['POPULAR', 'most-popular'], ['HOT', 'top-weekly'], ['RATED', 'top-rated'], ['NEW', 'latest']].forEach(([lbl, val]) => {
      p.appendChild(makeChip(lbl, state.sort === val, () => { state.sort = val; loadFeed(true); }));
    });
    EPORNER_CATS.forEach(cat => {
      const active = (state.filter || 'all') === cat && !state.query;
      s.appendChild(makeChip(cat.toUpperCase(), active, () => { state.query = ''; state.filter = cat; loadFeed(true); }));
    });
  } else if (state.tab === 'PREMIUM') {
    [['NEW', ''], ['POPULAR', 'most-popular/'], ['RATED', 'top-rated/']].forEach(([lbl, val]) => {
      p.appendChild(makeChip(lbl, state.sort === val, () => { state.sort = val; loadFeed(true); }));
    });
    PREMIUM_CATS.forEach(([lbl, val]) => {
      s.appendChild(makeChip(lbl, state.filter === val && !state.query, () => { state.query = ''; state.filter = val; loadFeed(true); }));
    });
  } else if (state.tab === 'MANGA') {
    MANGA_FILTERS.forEach(([lbl, val]) => {
      p.appendChild(makeChip(lbl, state.filter === val, () => { state.filter = val; loadFeed(true); }));
    });
  } else if (state.tab === 'DOUJIN') {
    [['RECENT', ''], ['TODAY', 'popular-today'], ['WEEK', 'popular-week'], ['ALL TIME', 'popular']].forEach(([lbl, val]) => {
      p.appendChild(makeChip(lbl, state.sort === val, () => { state.sort = val; loadFeed(true); }));
    });
    DOUJIN_TAGS.forEach(([lbl, val]) => {
      s.appendChild(makeChip(lbl, state.filter === val && !state.query, () => { state.query = ''; state.filter = val; loadFeed(true); }));
    });
  } else if (state.tab === 'VIDEOS') {
    ['trending', 'big boobs', 'ebony', 'asian', 'milf', 'hentai'].forEach(tag => {
      p.appendChild(makeChip(tag.toUpperCase(), (state.filter || 'trending') === tag, () => { state.filter = tag; loadFeed(true); }));
    });
  } else if (state.tab === 'HENTAI') {
    ['hentai', 'uncensored hentai', '3d hentai', 'ahegao', 'dark skin hentai', 'milf hentai'].forEach(tag => {
      p.appendChild(makeChip(tag.toUpperCase(), (state.filter || 'hentai') === tag, () => { state.filter = tag; loadFeed(true); }));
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
    if (state.tab === 'EPORNER') {
      const q = encodeURIComponent(state.query || state.filter || 'all');
      const order = ['most-popular', 'top-weekly', 'top-rated', 'latest'].includes(state.sort) ? state.sort : 'most-popular';
      const data = await fetchSmart(`https://www.eporner.com/api/v2/video/search/?query=${q}&per_page=40&page=${state.page}&thumbsize=medium&order=${order}&gay=1&lq=1&format=json`, true);
      list = (data.videos || []).map(v => ({
        kind: 'eporner',
        id: v.id,
        title: v.title,
        thumb: v.default_thumb?.src || '',
        badge: v.length_min || '',
        meta: `${v.views || 0} views`,
        url: v.url,
        embed: v.embed || `https://www.eporner.com/embed/${v.id}/`,
      }));
    } else if (state.tab === 'PREMIUM') {
      let url;
      const sortSeg = ['most-popular/', 'top-rated/'].includes(state.sort) ? state.sort : '';
      if (state.query) {
        const q = encodeURIComponent(state.query.trim().replace(/\s+/g, '-'));
        url = `https://www.freepornvideos.xxx/search/${q}/${sortSeg}${state.page > 1 ? state.page + '/' : ''}`;
      } else if (state.filter.startsWith('site:')) {
        const slug = state.filter.slice(5);
        url = `https://www.freepornvideos.xxx/sites/${slug}/${sortSeg}${state.page > 1 ? state.page + '/' : ''}`;
      } else if (state.filter) {
        url = `https://www.freepornvideos.xxx/categories/${state.filter}/${sortSeg}${state.page > 1 ? state.page + '/' : ''}`;
      } else {
        const base = sortSeg ? `/${sortSeg}` : '/latest-updates/';
        url = `https://www.freepornvideos.xxx${base}${state.page > 1 ? state.page + '/' : ''}`;
      }
      const html = await fetchSmart(url, false);
      const doc = new DOMParser().parseFromString(html, 'text/html');
      doc.querySelectorAll('div.margin-fix:not([id*=watched_right_now]) div.item').forEach(el => {
        const a = el.querySelector('a[href*="/videos/"]');
        const img = el.querySelector('img');
        if (!a) return;
        const thumb = img?.getAttribute('data-src') || img?.getAttribute('src') || '';
        const dur = el.querySelector('.duration')?.textContent?.replace(/Full Video/i, '').trim() || '';
        list.push({
          kind: 'premium',
          id: a.href,
          title: a.getAttribute('title') || img?.getAttribute('alt') || 'Video',
          thumb,
          badge: dur,
          meta: 'HD / 4K',
          url: a.getAttribute('href'),
        });
      });
    } else if (state.tab === 'MANGA') {
      const offset = (state.page - 1) * 24;
      const ratingQ = state.safeMode ? '&contentRating[]=safe' : '&contentRating[]=safe&contentRating[]=suggestive&contentRating[]=erotica';
      const langQ = state.filter ? `&originalLanguage[]=${state.filter}` : '';
      const qParam = state.query ? `&title=${encodeURIComponent(state.query)}` : '&order[followedCount]=desc';
      const data = await fetchSmart(`https://api.mangadex.org/manga?limit=24&offset=${offset}&includes[]=cover_art${ratingQ}${langQ}${qParam}`, true);
      list = (data.data || []).map(m => {
        const rel = (m.relationships || []).find(r => r.type === 'cover_art');
        const file = rel?.attributes?.fileName || '';
        const titleObj = m.attributes?.title || {};
        const title = titleObj.en || Object.values(titleObj)[0] || 'Untitled';
        return {
          kind: 'manga',
          id: m.id,
          title,
          thumb: file ? `https://uploads.mangadex.org/covers/${m.id}/${file}.256.jpg` : '',
          topBadge: (m.attributes?.originalLanguage || 'ja').toUpperCase(),
          badge: (m.attributes?.status || '').toUpperCase(),
          meta: '',
        };
      });
    } else if (state.tab === 'DOUJIN') {
      const sortQ = state.sort ? `&sort=${state.sort}` : '';
      const qVal = state.query || state.filter;
      const url = qVal
        ? `https://nhentai.net/api/v2/search?query=${encodeURIComponent(qVal)}&page=${state.page}${sortQ}`
        : (state.sort
            ? `https://nhentai.net/api/v2/search?query=-nclientv3&page=${state.page}&sort=${state.sort}`
            : `https://nhentai.net/api/v2/galleries?page=${state.page}`);
      const data = await fetchSmart(url, true);
      list = (data.result || []).map(g => ({
        kind: 'doujin',
        id: g.id,
        title: g.title?.pretty || g.title?.english || g.english_title || `#${g.id}`,
        thumb: g.thumbnail?.startsWith('http') ? g.thumbnail : `https://t1.nhentai.net/${(g.thumbnail || `galleries/${g.media_id}/thumb.jpg`).replace(/^\//, '')}`,
        topBadge: `#${g.id}`,
        badge: g.num_pages ? `${g.num_pages}P` : '',
        meta: '',
      }));
    } else {
      // VIDEOS / HENTAI via Eporner search index for reliable CORS-free browser playback
      const q = encodeURIComponent(state.query || state.filter || (state.tab === 'HENTAI' ? 'hentai' : 'all'));
      const data = await fetchSmart(`https://www.eporner.com/api/v2/video/search/?query=${q}&per_page=40&page=${state.page}&thumbsize=medium&order=most-popular&gay=1&lq=1&format=json`, true);
      list = (data.videos || []).map(v => ({
        kind: 'eporner',
        id: v.id,
        title: v.title,
        thumb: v.default_thumb?.src || '',
        badge: v.length_min || '',
        meta: `${v.views || 0} views`,
        url: v.url,
        embed: v.embed || `https://www.eporner.com/embed/${v.id}/`,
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

async function openItem(item) {
  const backdrop = document.getElementById('modalBackdrop');
  const titleEl = document.getElementById('modalTitle');
  const actionsEl = document.getElementById('modalActions');
  const bodyEl = document.getElementById('modalBody');

  backdrop.hidden = false;
  titleEl.textContent = item.title;
  actionsEl.innerHTML = '';
  bodyEl.innerHTML = '<div class="status-box">LOADING...</div>';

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

  try {
    if (item.kind === 'eporner' || item.kind === 'premium') {
      let sources = [];
      try {
        const html = await fetchSmart(item.url, false);
        const doc = new DOMParser().parseFromString(html, 'text/html');
        if (item.kind === 'eporner') {
          doc.querySelectorAll('span.download-h264 a, span.download-av1 a').forEach(a => {
            const href = a.getAttribute('href') || '';
            if (!href) return;
            const full = href.startsWith('http') ? href : `https://www.eporner.com${href}`;
            const q = (href.match(/(\d+)p/) || [])[1] || 'HD';
            sources.push({ label: `${q}p`, url: full });
          });
        } else {
          const matches = html.match(/https?:\/\/[^\s"'<>]+?\/get_file\/[^\s"'<>]+?\.mp4\//g) || [];
          [...new Set(matches)].forEach(u => {
            const q = (u.match(/_(\d+)m\.mp4/) || [])[1] || 'HD';
            sources.push({ label: `${q}p`, url: u });
          });
        }
      } catch (_) {}

      if (!sources.length && item.embed) {
        bodyEl.innerHTML = `<iframe class="video-player" style="height:56vh;border:none;" src="${item.embed}" allowfullscreen></iframe>`;
        return;
      }
      if (!sources.length) {
        bodyEl.innerHTML = `<div class="status-box">STREAM NOT FOUND IN BROWSER.<br><br><a class="btn-primary" href="${item.url}" target="_blank" rel="noopener">OPEN SOURCE PAGE</a></div>`;
        return;
      }

      bodyEl.innerHTML = `
        <video class="video-player" id="webVideo" controls autoplay playsinline src="${sources[0].url}"></video>
        <div class="chip-row" id="qualityRow"></div>
      `;
      const qRow = document.getElementById('qualityRow');
      sources.forEach((s, i) => {
        qRow.appendChild(makeChip(s.label, i === 0, () => {
          const v = document.getElementById('webVideo');
          const t = v.currentTime;
          v.src = s.url;
          v.currentTime = t;
          v.play();
        }));
      });
      const dl = document.createElement('a');
      dl.className = 'chip';
      dl.href = sources[0].url;
      dl.target = '_blank';
      dl.textContent = 'DOWNLOAD MP4';
      qRow.appendChild(dl);
    } else if (item.kind === 'manga') {
      const feed = await fetchSmart(`https://api.mangadex.org/manga/${item.id}/feed?limit=60&translatedLanguage[]=en&order[chapter]=desc`, true);
      const chs = (feed.data || []).filter(c => (c.attributes?.pages || 0) > 0);
      bodyEl.innerHTML = chs.length ? '' : '<div class="status-box">NO ENGLISH CHAPTERS</div>';
      chs.forEach(ch => {
        const row = document.createElement('div');
        row.className = 'chapter-row';
        row.innerHTML = `<span>CH. ${ch.attributes.chapter || '?'} ${escapeHtml(ch.attributes.title || '')}</span><span>${ch.attributes.pages}P</span>`;
        row.onclick = async () => {
          bodyEl.innerHTML = '<div class="status-box">LOADING PAGES...</div>';
          const srv = await fetchSmart(`https://api.mangadex.org/at-home/server/${ch.id}`, true);
          const pages = (srv.chapter?.data || []).map(f => `${srv.baseUrl}/data/${srv.chapter.hash}/${f}`);
          bodyEl.innerHTML = `<div class="reader-pages">${pages.map(p => `<img loading="lazy" src="${p}" />`).join('')}</div>`;
        };
        bodyEl.appendChild(row);
      });
    } else if (item.kind === 'doujin') {
      const d = await fetchSmart(`https://nhentai.net/api/v2/galleries/${item.id}`, true);
      const pages = (d.pages || []).map(p => p.path.startsWith('http') ? p.path : `https://i1.nhentai.net/${p.path.replace(/^\//, '')}`);
      bodyEl.innerHTML = `<div class="reader-pages">${pages.map(p => `<img loading="lazy" src="${p}" />`).join('')}</div>`;
    }
  } catch (err) {
    bodyEl.innerHTML = `<div class="status-box">ERROR: ${escapeHtml(err.message)}</div>`;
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
