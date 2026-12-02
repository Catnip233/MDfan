(() => {
  const root = document.documentElement;
  if (root.dataset.mdfanReader === 'ready') return;
  root.dataset.mdfanReader = 'ready';
  if (document.querySelector('section.page-content.article .post-content')) {
    root.dataset.mdfanLayout = 'article';
  }

  const style = document.createElement('style');
  style.textContent = `
    html[data-mdfan-layout="feed"] {
      --feed-canvas: #fff8f4;
      --feed-card: #fff;
      --feed-border: #e9e2ed;
      --feed-title: #24202a;
      --feed-subtle: #5f5966;
      --feed-accent: #513070;
      --feed-image: #f4eaf0;
    }
    html[data-mdfan-layout="feed"][data-mdfan-theme="dark"] {
      --feed-canvas: #1b1423;
      --feed-card: #292032;
      --feed-border: #3c3446;
      --feed-title: #f1eaf5;
      --feed-subtle: #c8bece;
      --feed-accent: #deb8ff;
      --feed-image: #302a37;
    }
    html[data-mdfan-layout="feed"] body { background: var(--feed-canvas) !important; }
    .mdfan-feed {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(100%, 325px), 1fr));
      align-items: start;
      gap: 12px; box-sizing: border-box; max-width: 1120px;
      margin: 0 auto; padding: 12px 10px 4px;
    }
    .mdfan-feed > .mdfan-card-shell {
      position: relative;
      display: block; min-width: 0; overflow: hidden; isolation: isolate;
      border: 1px solid var(--feed-border); border-radius: 17px;
      background: var(--feed-card); box-shadow: 0 2px 6px #2114310a;
    }
    .mdfan-card {
      display: block;
      color: var(--feed-title) !important; text-decoration: none;
      font: 15px/1.55 system-ui, sans-serif;
    }
    .mdfan-card:active { opacity: .82; }
    .mdfan-card:focus-visible { outline: 2px solid var(--feed-accent); outline-offset: 2px; }
    .mdfan-card > img {
      display: block; box-sizing: border-box; width: 100%; aspect-ratio: 16 / 9;
      object-fit: cover; background: var(--feed-image);
    }
    .mdfan-card[data-product] > img { object-fit: contain; }
    .mdfan-card-copy { padding: 12px 13px 48px; }
    html[data-mdfan-layout="feed"] .mdfan-card .mdfan-card-title {
      margin: 0; font: 700 19px/1.36 system-ui, sans-serif; letter-spacing: 0;
      color: var(--feed-title) !important; overflow-wrap: anywhere;
    }
    html[data-mdfan-layout="feed"] .mdfan-card .mdfan-card-summary {
      display: -webkit-box; -webkit-box-orient: vertical; -webkit-line-clamp: 3;
      overflow: hidden; overflow-wrap: anywhere; margin: 7px 0 0;
      color: var(--feed-subtle) !important; font: 14px/1.55 system-ui, sans-serif;
    }
    .mdfan-card-context, .mdfan-card-meta {
      display: block; color: var(--feed-subtle); font-size: 12px; line-height: 1.4;
    }
    .mdfan-card-context { margin-bottom: 5px; }
    .mdfan-card-meta { position: absolute; left: 13px; right: 105px; bottom: 15px; }
    .mdfan-card-price { color: var(--feed-accent); font-weight: 650; }
    .mdfan-card-favorite, .mdfan-card-share {
      position: absolute; right: 5px; bottom: 3px; width: 48px; height: 48px;
      border: 0; border-radius: 100%; color: var(--feed-accent); background: transparent;
      display: grid; place-items: center; padding: 0; cursor: pointer; touch-action: manipulation;
    }
    .mdfan-card-share { right: 53px; }
    .mdfan-card-favorite > svg, .mdfan-card-share > svg { width: 22px; height: 22px; fill: none; }
    .mdfan-card-favorite[aria-pressed="true"] > svg { fill: currentColor; }
    .mdfan-card-favorite:active, .mdfan-card-share:active { background: var(--feed-image); }
    .mdfan-card-favorite:focus-visible, .mdfan-card-share:focus-visible { outline: 2px solid var(--feed-accent); }
    @media (min-width: 690px) { .mdfan-feed { padding-inline: 16px; gap: 16px; } }
    html[data-mdfan-tablet-landscape="true"] .mdfan-feed {
      grid-template-columns: repeat(4, minmax(0, 1fr));
    }
    .mdfan-feed-status { margin: 0; padding: 18px 12px; text-align: center;
      font: 14px system-ui, sans-serif; min-height: 20px; }
    .mdfan-feed-status button { font: inherit; padding: 8px 16px; }
    html[data-mdfan-theme="dark"], html[data-mdfan-theme="dark"] body {
      color-scheme: dark; color: #e9e4ed !important; background: #1b1423 !important;
    }
    html[data-mdfan-theme="dark"] :is(main, .content, .news_row, .product-grid, .product-item,
      .feature-news, .product-item .detail, .article-body, .news-body, .article-content) {
      color: #e9e4ed !important; background-color: #1b1423 !important;
      border-color: #4c4653 !important;
    }
    html[data-mdfan-theme="dark"] :is(h1,h2,h3,h4,h5,p,li,td,blockquote,.title,.summary) {
      color: #e9e4ed !important;
    }
    html[data-mdfan-theme="dark"] :is(a,.price) { color: #deb8ff !important; }
    html[data-mdfan-theme="dark"] :is(.meta,.meta span,.time,.comment) { color: #c6bfcc !important; }

    html[data-mdfan-layout="article"] {
      --reader-text: #24212a;
      --reader-muted: #5e5965;
      --reader-divider: #ded9e2;
      --reader-link: #604090;
    }
    html[data-mdfan-layout="article"][data-mdfan-theme="dark"] {
      --reader-text: #e9e4ed;
      --reader-muted: #c6bfcc;
      --reader-divider: #4c4653;
      --reader-link: #deb8ff;
    }
    html[data-mdfan-layout="article"], html[data-mdfan-layout="article"] body {
      max-width: 100%;
      overflow-x: hidden;
      overflow-x: clip;
    }
    html[data-mdfan-layout="article"] body > .wrap {
      box-sizing: border-box; width: 100% !important;
      max-width: 800px !important; margin: 0 auto !important;
      overflow: hidden;
    }
    html[data-mdfan-layout="article"] .feature-slides,
    html[data-mdfan-layout="article"] .flex-viewport {
      max-width: 100%; min-width: 0; overflow: hidden;
    }
    html[data-mdfan-layout="article"] .page-content.article {
      box-sizing: border-box; width: 100% !important; max-width: 760px !important;
      margin: 0 auto !important; padding: 20px clamp(20px, 6.15vw, 32px) 32px !important;
    }
    html[data-mdfan-layout="article"] .page-content.article .main-content {
      box-sizing: border-box; width: 100% !important; padding: 0 !important;
      color: var(--reader-text); font-family: system-ui, sans-serif;
    }
    html[data-mdfan-layout="article"] .main-content > :is(.main-title,.main-info,.post-content) {
      box-sizing: border-box; width: 100% !important;
      padding-inline: 0 !important;
    }
    html[data-mdfan-layout="article"] .main-title h2 {
      margin: 0 0 14px !important; color: var(--reader-text) !important;
      font-size: clamp(25px, 5.5vw, 34px) !important;
      font-weight: 750 !important; line-height: 1.28 !important;
      overflow-wrap: anywhere;
    }
    html[data-mdfan-layout="article"] .main-info {
      margin: 0 0 22px !important; padding-bottom: 14px !important;
      border-bottom: 1px solid var(--reader-divider) !important;
      color: var(--reader-muted) !important; font-size: 13px !important; line-height: 1.5 !important;
    }
    html[data-mdfan-layout="article"] .post-content {
      color: var(--reader-text) !important; font-size: 17px !important;
      line-height: 1.85 !important; overflow-wrap: anywhere;
    }
    html[data-mdfan-layout="article"] .post-content :is(p,ul,ol,blockquote) {
      margin: 0 0 1em !important; font-size: inherit !important; line-height: inherit !important;
    }
    html[data-mdfan-layout="article"] .post-content :is(h2,h3,h4) {
      margin: 1.5em 0 0.6em !important; font-weight: 700 !important; line-height: 1.4 !important;
    }
    html[data-mdfan-layout="article"] .post-content h2 { font-size: 1.35em !important; }
    html[data-mdfan-layout="article"] .post-content h3 { font-size: 1.16em !important; }
    html[data-mdfan-layout="article"] .post-content a {
      color: var(--reader-link) !important; text-decoration: underline;
      text-underline-offset: 0.15em;
    }
    html[data-mdfan-layout="article"] .post-content :is(img,video) {
      max-width: 100% !important; height: auto !important; border-radius: 8px;
      margin-inline: 0 !important;
    }
    html[data-mdfan-layout="article"] .post-content iframe { max-width: 100% !important; }
    html[data-mdfan-layout="article"] .post-content :is(pre,table) {
      display: block; max-width: 100%; overflow-x: auto;
    }
  `;
  document.head.appendChild(style);

  if (location.hostname !== 'm.midifan.com' ||
      !/^\/(news|hardware|software|article)\.php$/.test(location.pathname)) return;

  const listSelector = 'section.news_row, section.product-grid';
  const pagerSelector = 'section.pagenum_row';
  const originalList = document.querySelector(listSelector);
  const pager = document.querySelector(pagerSelector);
  if (!originalList) return;

  const directCards = container => Array.from(container.children)
    .filter(card => card.matches('a.feature-news[href]'));
  const seen = new Set();
  const renderedCards = [];
  const list = document.createElement('section');
  list.className = 'mdfan-feed';
  let favorites = new Set();
  function updateFavorite(button) {
    const saved = favorites.has(button.dataset.url);
    button.setAttribute('aria-label', saved ? '取消收藏' : '收藏文章');
    button.setAttribute('aria-pressed', String(saved));
  }
  window.mdfanSetFavorites = urls => {
    favorites = new Set(urls);
    list.querySelectorAll('.mdfan-card-favorite').forEach(updateFavorite);
  };

  function extractCard(source, base) {
    const value = selector => source.querySelector(selector)?.textContent.trim() || '';
    const title = value('.title');
    const url = new URL(source.getAttribute('href'), base);
    if (!title || url.origin !== location.origin) return null;

    let cover = '';
    const imageStyle = source.querySelector('.title-image')?.getAttribute('style') || '';
    const imageMatch = /url\(\s*['"]?([^'")]+)['"]?\s*\)/i.exec(imageStyle);
    if (imageMatch) {
      const imageUrl = new URL(imageMatch[1].trim(), base);
      if (imageUrl.protocol === 'http:') imageUrl.protocol = 'https:';
      if (imageUrl.protocol === 'https:' &&
          (imageUrl.hostname === 'midifan.com' || imageUrl.hostname.endsWith('.midifan.com'))) {
        cover = imageUrl.href;
      }
    }
    return {
      url: url.href, title, cover, product: source.classList.contains('product-item'),
      context: [value('.company'), value('.category')].filter(Boolean).join(' · '),
      summary: value('.summary'), price: value('.price'),
      meta: [value('.time'), value('.comment')].filter(Boolean).join(' · ')
    };
  }

  function renderCard(data, eager) {
    if (!data) return null;
    const url = new URL(data.url, location.href);
    if (url.origin !== location.origin || seen.has(url.href)) return null;
    const { title, cover, product, context, summary, price, meta } = data;
    const card = document.createElement('a');
    card.className = 'mdfan-card';
    card.href = url.href;
    if (product) card.dataset.product = '';
    if (cover) {
      const imageUrl = new URL(cover);
      if (imageUrl.protocol === 'https:' &&
          (imageUrl.hostname === 'midifan.com' || imageUrl.hostname.endsWith('.midifan.com'))) {
        const image = document.createElement('img');
        image.alt = '';
        image.loading = eager ? 'eager' : 'lazy';
        image.decoding = 'async';
        image.addEventListener('error', () => image.remove(), { once: true });
        image.src = imageUrl.href;
        card.appendChild(image);
      }
    }

    const copy = document.createElement('div');
    copy.className = 'mdfan-card-copy';
    function add(tag, className, text) {
      if (!text) return;
      const node = document.createElement(tag);
      node.className = className;
      node.textContent = text;
      copy.appendChild(node);
    }
    add('span', 'mdfan-card-context', context);
    add('h2', 'mdfan-card-title', title);
    add('p', 'mdfan-card-summary', summary);
    add('span', price ? 'mdfan-card-meta mdfan-card-price' : 'mdfan-card-meta', price || meta);
    card.appendChild(copy);
    const button = document.createElement('button');
    button.type = 'button';
    button.className = 'mdfan-card-favorite';
    const svg = document.createElementNS('http://www.w3.org/2000/svg', 'svg');
    svg.setAttribute('viewBox', '0 0 24 24');
    svg.setAttribute('aria-hidden', 'true');
    const heart = document.createElementNS(svg.namespaceURI, 'path');
    heart.setAttribute('d', 'M12 20.5 4.7 13.6C.8 9.9 3 4.4 7.2 4.4c2 0 3.6 1 4.8 2.6 1.2-1.6 2.8-2.6 4.8-2.6 4.2 0 6.4 5.5 2.5 9.2Z');
    heart.setAttribute('stroke', 'currentColor');
    heart.setAttribute('stroke-width', '1.75');
    heart.setAttribute('stroke-linejoin', 'round');
    svg.appendChild(heart);
    button.appendChild(svg);
    button.dataset.url = url.origin + url.pathname + '?id=' + encodeURIComponent(url.searchParams.get('id') || '');
    updateFavorite(button);
    button.addEventListener('click', () => {
      const action = new URL('mdfan://favorite');
      action.search = new URLSearchParams({ url: button.dataset.url, title, cover }).toString();
      location.href = action.href;
    });
    const share = document.createElement('button');
    share.type = 'button';
    share.className = 'mdfan-card-share';
    share.setAttribute('aria-label', '分享文章');
    const shareIcon = document.createElementNS(svg.namespaceURI, 'svg');
    shareIcon.setAttribute('viewBox', '0 0 24 24');
    shareIcon.setAttribute('aria-hidden', 'true');
    const sharePath = document.createElementNS(svg.namespaceURI, 'path');
    sharePath.setAttribute('fill', 'currentColor');
    sharePath.setAttribute('d', 'M18 16a3 3 0 0 0-2.4 1.2L8.9 13.3a3.1 3.1 0 0 0 0-2.6l6.7-3.9A3 3 0 1 0 15 5c0 .2 0 .4.1.6L8.3 9.5a3 3 0 1 0 0 5l6.8 4a3 3 0 1 0 2.9-2.5Z');
    shareIcon.appendChild(sharePath);
    share.appendChild(shareIcon);
    share.addEventListener('click', () => {
      location.href = 'mdfan://share?url=' + encodeURIComponent(button.dataset.url);
    });
    const shell = document.createElement('div');
    shell.className = 'mdfan-card-shell';
    shell.dataset.articleUrl = url.href;
    shell.append(card, share, button);
    seen.add(url.href);
    renderedCards.push(data);
    return shell;
  }

  const current = new URL(location.href);
  const positionKey = 'mdfan-feed-v1:' + current.pathname + current.search;
  let snapshot;
  try {
    if (performance.getEntriesByType('navigation')[0]?.type === 'back_forward') {
      snapshot = JSON.parse(sessionStorage.getItem(positionKey) || 'null');
    }
  } catch {}
  history.scrollRestoration = 'manual';
  const initialCards = Array.isArray(snapshot?.cards) && snapshot.cards.length ? snapshot.cards :
    directCards(originalList).map(source => extractCard(source, current));
  initialCards.forEach((data, index) => {
    const card = renderCard(data, index < 2);
    if (card) list.appendChild(card);
  });
  if (!list.childElementCount) return;
  originalList.replaceWith(list);
  root.dataset.mdfanLayout = 'feed';
  window.mdfanHomeSnapshot = () => renderedCards.slice(0, 8);

  const pageNumber = url => Number(url.searchParams.get('page') || '1');

  function followingPage(pagination, current) {
    if (!pagination) return null;
    for (const link of pagination.querySelectorAll('a[href]')) {
      const candidate = new URL(link.getAttribute('href'), current);
      if (candidate.origin === current.origin && candidate.pathname === current.pathname &&
          pageNumber(candidate) === pageNumber(current) + 1) {
        const rawKey = /(?:^|[?&])key=([^&]*)/.exec(current.search)?.[1];
        if (rawKey !== undefined) {
          const fields = candidate.search.slice(1).split('&').filter(field => !field.startsWith('key='));
          candidate.search = [...fields, 'key=' + rawKey].join('&');
        }
        return candidate;
      }
    }
    return null;
  }

  let next = snapshot ? (snapshot.next ? new URL(snapshot.next, current) : null) : followingPage(pager, current);
  if (next && (next.origin !== current.origin || next.pathname !== current.pathname)) next = null;
  let loading = false;
  function savePosition() {
    if (!renderedCards.length) return;
    const anchor = [...list.children].find(card => card.getBoundingClientRect().bottom > 0);
    try {
      sessionStorage.setItem(positionKey, JSON.stringify({
        cards: renderedCards, next: next?.href || null, y: scrollY,
        anchor: anchor?.dataset.articleUrl, top: anchor?.getBoundingClientRect().top
      }));
    } catch {}
  }
  list.addEventListener('click', event => {
    if (event.target.closest('.mdfan-card')) savePosition();
  });
  window.addEventListener('pagehide', savePosition);
  function restorePosition() {
    if (!snapshot) return;
    const anchor = [...list.children].find(card => card.dataset.articleUrl === snapshot.anchor);
    const offset = anchor && Number.isFinite(snapshot.top) ?
      scrollY + anchor.getBoundingClientRect().top - snapshot.top : snapshot.y;
    scrollTo(0, offset || 0);
  }
  restorePosition();
  if (!next) return;

  const status = document.createElement('div');
  status.className = 'mdfan-feed-status';
  status.setAttribute('role', 'status');
  pager.after(status);
  pager.hidden = true;
  pager.style.setProperty('display', 'none', 'important');
  const footer = document.querySelector('body > footer');
  if (footer) footer.style.setProperty('display', 'none', 'important');

  function waitForRenderSlot() {
    return new Promise(resolve => {
      if (typeof requestIdleCallback === 'function') requestIdleCallback(resolve, { timeout: 160 });
      else setTimeout(resolve, 0);
    });
  }

  async function load() {
    if (!next || loading) return;
    loading = true;
    observer.unobserve(status);
    if (status.getBoundingClientRect().top < innerHeight) status.textContent = '加载下一页…';
    try {
      const response = await fetch(next.href, { redirect: 'error' });
      if (!response.ok) throw new Error('Page request failed');
      const charset = /charset\s*=\s*["']?([\w-]+)/i.exec(response.headers.get('content-type') || '');
      const encoded = await response.arrayBuffer();
      await waitForRenderSlot();
      // A template keeps the source page inert, including its ads and images.
      const template = document.createElement('template');
      const html = new TextDecoder(charset?.[1] || document.characterSet).decode(encoded);
      const sections = html.match(/<section\b[^>]*class=["'][^"']*\b(?:news_row|product-grid|pagenum_row)\b[^"']*["'][^>]*>[\s\S]*?<\/section\s*>/gi);
      template.innerHTML = sections?.length === 2 ? sections.join('') : html;
      const incoming = template.content;
      const incomingList = incoming.querySelector(listSelector);
      if (!incomingList) throw new Error('Missing list');
      const more = followingPage(incoming.querySelector(pagerSelector), next);
      const fragment = document.createDocumentFragment();
      const cards = directCards(incomingList);
      for (const [index, card] of cards.entries()) {
        if (index % 4 === 0) await waitForRenderSlot();
        const rendered = renderCard(extractCard(card, next), fragment.childElementCount < 3);
        if (rendered) fragment.appendChild(rendered);
      }
      if (!fragment.childElementCount) throw new Error('No new entries');
      list.appendChild(fragment);
      next = more;
      status.textContent = next ? '' : '已到最后一页';
    } catch {
      const retry = document.createElement('button');
      retry.type = 'button';
      retry.textContent = '加载失败，点击重试';
      retry.onclick = load;
      status.replaceChildren(retry);
      return;
    } finally {
      loading = false;
    }
    if (next) observer.observe(status);
  }

  // Keep multiple screens buffered so a fast fling rarely reaches the loading marker.
  let observer;
  function observeAhead() {
    observer?.disconnect();
    const distance = Math.max(1200, Math.round(window.innerHeight * 4));
    observer = new IntersectionObserver(entries => {
      if (entries.some(entry => entry.isIntersecting)) load();
    }, { rootMargin: `0px 0px ${distance}px 0px` });
    if (next && !loading && !status.querySelector('button')) observer.observe(status);
  }
  observeAhead();
  window.addEventListener('resize', observeAhead);
})();
