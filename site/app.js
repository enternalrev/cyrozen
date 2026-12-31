const TABS = [
  {
    id: 'VIDEOS',
    label: 'VIDEOS',
    safe: false,
    chips: ['HOT', 'TOP VIEWS', 'BIG BOOBS', 'BLACK SKIN'],
    cards: [
      { title: '4K Studio Session', meta: '1.2M · 94%', badge: '24:10' },
      { title: 'Late Night POV', meta: '840K · 91%', badge: '18:45' },
      { title: 'Behind The Scenes', meta: '510K · 89%', badge: '15:20' },
      { title: 'Weekend Special', meta: '390K · 93%', badge: '31:04' },
    ],
  },
  {
    id: 'PREMIUM',
    label: 'PREMIUM',
    safe: false,
    chips: ['POPULAR', 'CHANNELS', 'MODELS', 'BRAZZERS'],
    cards: [
      { title: 'Blacked: Midnight', meta: 'HD / 4K', badge: '42:18' },
      { title: 'Naughty America', meta: 'HD / 4K', badge: '34:05' },
      { title: 'Luna Star Showcase', meta: '504K', badge: '29:50' },
      { title: 'Abigaiil Morris', meta: '310K', badge: '26:12' },
    ],
  },
  {
    id: 'EPORNER',
    label: 'EPORNER',
    safe: false,
    chips: ['POPULAR', '4K UHD', 'BIG BOOBS', 'EBONY'],
    cards: [
      { title: 'Ultra HD 60fps', meta: '2.1M · 4.9★', badge: '28:11' },
      { title: '4K Studio Cut', meta: '980K · 4.8★', badge: '35:40' },
      { title: 'Creator Feature', meta: '610K · 4.7★', badge: '19:05' },
      { title: 'Full Length Clip', meta: '430K · 4.9★', badge: '44:22' },
    ],
  },
  {
    id: 'HENTAI',
    label: 'HENTAI',
    safe: false,
    chips: ['HOT', 'RANDOM', 'DARK SKIN', 'UNCENSORED'],
    cards: [
      { title: 'Yukionna-san Ep 8', meta: '10K · ★4.9', badge: 'HD' },
      { title: 'Succubus Appli Ep 1', meta: '3.5K · ★4.9', badge: 'HD' },
      { title: 'Gals Fiction Ep 1', meta: '4.6K · ★5.0', badge: 'HD' },
      { title: 'Miboujin Ep 2', meta: '8.2K · ★4.8', badge: 'HD' },
    ],
  },
  {
    id: 'MANGA',
    label: 'MANGA',
    safe: true,
    chips: ['ALL', 'MANGA', 'MANHWA', 'ACTION'],
    cards: [
      { title: 'Solo Leveling', meta: 'MANHWA', badge: 'ONGOING' },
      { title: 'Sakamoto Days', meta: 'MANGA', badge: 'ONGOING' },
      { title: 'Omniscient Reader', meta: 'MANHWA', badge: 'ONGOING' },
      { title: 'Dandadan', meta: 'MANGA', badge: 'ONGOING' },
    ],
  },
  {
    id: 'DOUJIN',
    label: 'DOUJIN',
    safe: false,
    chips: ['RECENT', '+ ALL TAGS', 'LARGE BREASTS', 'FULL COLOR'],
    cards: [
      { title: '#710574 · Blue Archive', meta: 'ENGLISH', badge: '32P' },
      { title: '#710571 · Full Color', meta: 'JAPANESE', badge: '24P' },
      { title: '#709768 · Translated', meta: 'ENGLISH', badge: '40P' },
      { title: '#708412 · Uncensored', meta: 'ENGLISH', badge: '28P' },
    ],
  },
];

let safeMode = false;
let activeTab = 'VIDEOS';

function applyTheme(theme) {
  document.documentElement.setAttribute('data-theme', theme);
  localStorage.setItem('cyrozen_site_theme', theme);
}

function toggleTheme() {
  const cur = document.documentElement.getAttribute('data-theme') || 'dark';
  applyTheme(cur === 'dark' ? 'light' : 'dark');
}

function toggleSafeMode() {
  safeMode = !safeMode;
  document.getElementById('safeBadge').hidden = !safeMode;
  document.getElementById('phoneSafe').hidden = !safeMode;
  document.getElementById('brandDot').classList.toggle('safe', safeMode);
  document.getElementById('phoneDot').classList.toggle('safe', safeMode);
  if (safeMode) activeTab = 'MANGA';
  renderPhone();
}

function renderPhone() {
  const visible = safeMode ? TABS.filter(t => t.safe) : TABS;
  const current = visible.find(t => t.id === activeTab) || visible[0];
  activeTab = current.id;

  const chipsEl = document.getElementById('phoneChips');
  chipsEl.innerHTML = current.chips
    .map((c, idx) => `<span class="chip ${idx === 0 ? 'active' : ''}">${c}</span>`)
    .join('');

  const gridEl = document.getElementById('phoneGrid');
  gridEl.innerHTML = current.cards
    .map(
      c => `
      <div class="mock-card">
        <div class="mock-thumb"><span class="mock-badge">${c.badge}</span></div>
        <div class="mock-body">
          <div class="mock-title">${c.title}</div>
          <div class="mock-meta">${c.meta}</div>
        </div>
      </div>`
    )
    .join('');

  const navEl = document.getElementById('phoneNav');
  navEl.innerHTML = visible
    .map(
      t => `
      <button class="nav-item ${t.id === activeTab ? 'active' : ''}" data-tab="${t.id}">
        <span>${t.label}</span>
        <span class="nav-pill"></span>
      </button>`
    )
    .join('');

  navEl.querySelectorAll('button[data-tab]').forEach(btn => {
    btn.addEventListener('click', () => {
      activeTab = btn.dataset.tab;
      renderPhone();
    });
  });
}

async function hydrateLatestRelease() {
  try {
    const res = await fetch('https://api.github.com/repos/enternalrev/cyrozen/releases/latest');
    if (!res.ok) return;
    const data = await res.json();
    const tag = (data.tag_name || '').trim();
    const apk = (data.assets || []).find(a => (a.name || '').endsWith('.apk'));
    if (tag) {
      document.getElementById('versionTag').textContent = `ANDROID · NOTHING-OS UI · ${tag.toUpperCase()}`;
      document.getElementById('releaseFooter').textContent = `LATEST RELEASE: ${tag.toUpperCase()}`;
    }
    if (apk && apk.browser_download_url) {
      document.getElementById('heroDownload').href = apk.browser_download_url;
      document.getElementById('navDownload').href = apk.browser_download_url;
    }
  } catch (_) {}
}

applyTheme(localStorage.getItem('cyrozen_site_theme') || 'dark');
document.getElementById('themeToggle').addEventListener('click', toggleTheme);
document.getElementById('phoneThemeBtn').addEventListener('click', toggleTheme);
document.getElementById('safeToggle').addEventListener('click', toggleSafeMode);
document.getElementById('phoneSafeBtn').addEventListener('click', toggleSafeMode);
renderPhone();
hydrateLatestRelease();
