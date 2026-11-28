// The browser only fetches and draws. All searching and ranking happens in Java.
// All data is added as text nodes (never innerHTML), so it cannot inject HTML.

const view = document.getElementById('view');
const profileSelect = document.getElementById('profile');
const PARTS_OF_SPEECH = ['noun', 'verb', 'adjective', 'adverb', 'pronoun', 'preposition', 'conjunction',
  'interjection', 'determiner', 'numeral', 'article', 'exclamation', 'proper noun'];

// el('p', {class: 'x', onclick: f}, 'text', childNode)
function el(tag, props, ...children) {
  const node = document.createElement(tag);
  for (const [key, value] of Object.entries(props || {})) {
    if (key.startsWith('on')) node.addEventListener(key.slice(2), value);
    else node.setAttribute(key, value);
  }
  node.append(...children.filter(c => c !== null && c !== undefined));
  return node;
}

async function api(path, method = 'GET', body) {
  const options = { method };
  if (body) {
    options.headers = { 'Content-Type': 'application/json' };
    options.body = JSON.stringify(body);
  }
  const response = await fetch('/api/' + path, options);
  const data = await response.json();
  if (!response.ok) {
    const error = new Error(data.error);
    error.status = response.status;
    throw error;
  }
  return data;
}

const enc = encodeURIComponent;
const wordLink = word => el('a', { href: '#/search/' + enc(word) }, word);
const showError = (box, error) => box.replaceChildren(el('p', { class: 'error' }, error.message));
const profileId = () => profileSelect.value;

async function loadProfiles(selected) {
  const profiles = await api('profiles');
  profileSelect.replaceChildren(el('option', { value: '' }, '(none)'),
    ...profiles.map(p => el('option', { value: p.id }, p.name)));
  profileSelect.value = selected || '';
}

function remember(id) {
  try { localStorage.setItem('profile', id); } catch (e) { /* private window */ }
}

function remembered() {
  try { return localStorage.getItem('profile'); } catch (e) { return ''; }
}

// ---------- word card ----------
async function wordCard(entry) {
  const favorites = profileId() ? await api('favorites?profile=' + profileId()) : [];
  let saved = favorites.includes(entry.word);
  const star = el('button', { class: 'quiet', type: 'button' }, '');
  const drawStar = () => { star.textContent = saved ? '★ Saved' : '☆ Save'; };
  drawStar();
  star.addEventListener('click', async () => {
    if (!profileId()) { alert('Pick a profile first.'); return; }
    await api(`favorites?profile=${profileId()}&word=${enc(entry.word)}`, saved ? 'DELETE' : 'PUT');
    saved = !saved;
    drawStar();
  });

  const audio = entry.audioUrl ? el('button', { class: 'quiet', type: 'button',
    onclick: () => new Audio(entry.audioUrl).play().catch(() => alert('Audio needs an internet connection.')) },
    '▶ Listen') : null;

  const meanings = el('ol', {}, ...entry.meanings.map(m => el('li', {},
    el('span', { class: 'pos' }, m.partOfSpeech), ' ', m.definition,
    ...m.examples.map(x => el('p', { class: 'example' }, '“' + x + '”')))));
  const hasExample = entry.meanings.some(m => m.examples.length);

  const related = (label, words) => words && words.length
    ? el('p', { class: 'meta' }, label + ': ', words.join(', ')) : null;

  return el('article', { class: 'card' },
    el('h2', { class: 'headword' }, entry.word),
    el('div', { class: 'row-actions' },
      entry.phonetic ? el('span', { class: 'ipa' }, entry.phonetic) : null, audio, star,
      el('a', { href: '#/manage/' + enc(entry.word) }, 'Edit')),
    entry.audioUrl && entry.audioCredit ? el('p', { class: 'meta' }, 'Audio: ' + entry.audioCredit) : null,
    meanings,
    hasExample ? null : el('p', { class: 'meta' }, 'No example yet. Use Edit to add one.'),
    related('Synonyms', entry.synonyms), related('Antonyms', entry.antonyms),
    entry.categories.length ? el('p', { class: 'meta' }, 'Categories: ' + entry.categories.join(', ')) : null);
}

// ---------- suggestions ----------
function suggestionLink(typed, word) {
  const link = wordLink(word);
  link.addEventListener('click', async event => {
    if (!profileId()) return;   // an ordinary link
    event.preventDefault();
    try {
      await api('fingerprint?profile=' + profileId(), 'POST', { typed, chosen: word });
    } catch (error) {
      console.warn(error.message);   // not logged, but still show the word
    }
    location.hash = link.hash;
  });
  return link;
}

function didYouMean(data) {
  if (!data.suggestions.length) {
    return el('p', {}, `"${data.query}" is not in the dictionary, and nothing is close. `,
      el('a', { href: '#/manage' }, 'Add it'));
  }
  return el('section', { class: 'card' },
    el('h2', {}, `"${data.query}" is not in the dictionary. Did you mean:`),
    el('p', { class: 'meta' }, profileId() ? 'Clicking a word teaches your Typo Fingerprint.'
      : 'Pick a profile to make these suggestions learn your habits.'),
    el('ul', { class: 'words' }, ...data.suggestions.map(s => el('li', {},
      suggestionLink(data.query, s.word), s.definition,
      el('p', { class: 'meta' }, `score ${s.score.toFixed(2)} (lower is better): ${s.reasons.join('; ')}`)))));
}

// ---------- prefix search (the Java Trie does the matching) ----------
const prefixMatches = (prefix, limit) => api(`prefix?q=${enc(prefix)}&limit=${limit}&sort=alpha`);
const wordChips = words => el('div', {}, ...words.map(w => el('a', { class: 'chip', href: '#/search/' + enc(w) }, w)));

// A box that lists matching words while you type.
function prefixBox() {
  const input = el('input', { type: 'search', maxlength: 64, autocomplete: 'off', placeholder: 'e.g. comp' });
  const matches = el('div', { 'aria-live': 'polite' });
  input.addEventListener('input', async () => {
    const prefix = input.value.trim();
    try {
      const words = prefix ? await prefixMatches(prefix, 50) : [];
      if (prefix !== input.value.trim()) return;   // an older, slower answer: ignore it
      matches.replaceChildren(!prefix ? '' : words.length ? wordChips(words) : el('p', {}, 'No words start with that.'));
    } catch (error) {
      showError(matches, error);
    }
  });
  return el('section', { class: 'card' }, el('label', { class: 'field' }, 'Words starting with...', input), matches);
}

// ---------- pages ----------
async function searchPage(query) {
  const input = el('input', { type: 'search', placeholder: 'Type a word', 'aria-label': 'Word', autocomplete: 'off' });
  input.value = query || '';
  const result = el('div');
  // Autocomplete: the browser's own <datalist> shows what the Java Trie returns.
  const options = el('datalist', { id: 'completions' });
  input.setAttribute('list', 'completions');
  input.addEventListener('input', async () => {
    const prefix = input.value.trim();
    const words = prefix ? await api('prefix?q=' + enc(prefix)) : [];
    if (prefix === input.value.trim()) options.replaceChildren(...words.map(w => el('option', { value: w })));
  });
  view.replaceChildren(el('form', { class: 'search', onsubmit: event => {
    event.preventDefault();
    const target = '#/search/' + enc(input.value.trim().toLowerCase());
    if (location.hash === target) route(); else location.hash = target;
  } }, input, options, el('button', {}, 'Search')), result);
  input.focus();
  if (!query) return;
  try {
    const data = await api('search?q=' + enc(query) + '&profile=' + profileId());
    if (data.found) {
      result.replaceChildren(await wordCard(data.found));
      return;
    }
    if (data.notice) {   // a real word, but its meaning could not be fetched
      result.replaceChildren(el('article', { class: 'card' },
        el('h2', { class: 'headword' }, data.query), el('p', {}, data.notice)));
      return;
    }
    const starting = await prefixMatches(data.query, 10);
    result.replaceChildren(didYouMean(data));
    if (starting.length) {
      result.prepend(el('section', { class: 'card' },
        el('h2', {}, `Words starting with "${data.query}"`), wordChips(starting)));
    }
  } catch (error) {
    showError(result, error);
  }
}

function wordList(data) {
  return el('ul', { class: 'words' }, ...data.words.map(w => el('li', {},
    wordLink(w.word), el('span', { class: 'pos' }, w.partOfSpeech), ' ', w.definition)));
}

// A word list with a sort menu and previous / next buttons.
async function pagedList(box, url) {
  let page = 1;
  let sort = 'alpha';
  async function draw() {
    try {
      const data = await api(`${url}&sort=${sort}&page=${page}&size=15`);
      const menu = el('select', { onchange: e => { sort = e.target.value; page = 1; draw(); } },
        el('option', { value: 'alpha' }, 'A-Z'), el('option', { value: 'freq' }, 'Most common'),
        el('option', { value: 'length' }, 'Shortest'));
      menu.value = sort;
      const button = (label, to) => {
        const b = el('button', { class: 'quiet', type: 'button', onclick: () => { page = to; draw(); } }, label);
        b.disabled = to < 1 || to > data.pages;
        return b;
      };
      box.replaceChildren(el('label', {}, 'Sort: ', menu),
        data.total ? wordList(data) : el('p', {}, 'No words here yet.'),
        el('div', { class: 'row-actions' }, button('← Previous', data.page - 1),
          el('span', {}, `Page ${data.page} of ${data.pages} (${data.total} words)`), button('Next →', data.page + 1)));
    } catch (error) {
      showError(box, error);
    }
  }
  await draw();
}

async function browsePage(letter = 'a') {
  const letters = el('div', { class: 'letters' }, ...'abcdefghijklmnopqrstuvwxyz'.split('').map(c =>
    el('a', { class: 'chip' + (c === letter ? ' active' : ''), href: '#/browse/' + c }, c.toUpperCase())));
  const list = el('div');
  view.replaceChildren(el('h1', {}, 'Browse A-Z'), prefixBox(), letters, list);
  await pagedList(list, 'words?letter=' + enc(letter));
}

async function categoriesPage(name) {
  const data = await api('categories');
  const chips = items => el('div', {}, ...items.map(c => el('a',
    { class: 'chip' + (c.name === name ? ' active' : ''), href: '#/categories/' + enc(c.name) },
    `${c.name} (${c.count})`)));
  const input = el('input', { placeholder: 'New category name', maxlength: 40, required: '' });
  const message = el('div');
  const list = el('div');
  view.replaceChildren(el('h1', {}, 'Categories'),
    el('h3', {}, 'By part of speech'), chips(data.partsOfSpeech),
    el('h3', {}, 'Custom'), chips(data.custom),
    el('form', { class: 'row-actions', onsubmit: async event => {
      event.preventDefault();
      try { await api('categories', 'POST', { name: input.value }); route(); }
      catch (error) { showError(message, error); }
    } }, input, el('button', {}, 'Create')),
    message, name ? el('h2', {}, name) : null, list);
  if (name) await pagedList(list, 'categories?name=' + enc(name));
}

async function favoritesPage() {
  view.replaceChildren(el('h1', {}, 'Favorites'));
  if (!profileId()) {
    view.append(el('p', {}, 'Pick a profile at the top to see its favorites.'));
    return;
  }
  const words = await api('favorites?profile=' + profileId());
  view.append(words.length ? el('ul', { class: 'words' }, ...words.map(w => el('li', {}, wordLink(w))))
    : el('p', {}, 'No favorites yet. Open a word and press Save.'));
}

// ---------- word lab: sounds-like ----------
async function labPage(argument) {
  const [first = 'fonetik', second = 'phonetic'] = (argument || '').split(',').filter(Boolean);
  const a = el('input', { 'aria-label': 'First spelling', maxlength: 64, required: '' });
  const b = el('input', { 'aria-label': 'Second spelling', maxlength: 64, required: '' });
  a.value = first;
  b.value = second;
  const result = el('div');
  view.replaceChildren(el('h1', {}, 'Word Lab: sounds like'),
    el('form', { class: 'row-actions', onsubmit: event => {
      event.preventDefault();
      const target = '#/lab/' + enc(a.value + ',' + b.value);
      if (location.hash === target) route(); else location.hash = target;
    } }, a, el('span', {}, 'compared with'), b, el('button', {}, 'Compare')), result);
  try {
    const data = await api(`lab?q=${enc(first)}&other=${enc(second)}`);
    const row = (label, x, y) => el('tr', {}, el('th', {}, label), el('td', {}, x), el('td', {}, y),
      el('td', {}, x === y ? '\u2713 match' : '\u2717 miss'));
    const bucket = (title, words) => el('div', {}, el('h3', {}, title),
      words.length ? el('div', {}, ...words.map(w => el('a', { class: 'chip', href: '#/search/' + enc(w) }, w)))
        : el('p', {}, 'No dictionary word has this code.'));
    result.replaceChildren(el('div', { class: 'table-wrap card' }, el('table', {},
      el('tr', {}, el('th', {}, ''), el('th', {}, data.word.text), el('th', {}, data.other.text), el('th', {}, '')),
      row('Soundex', data.word.soundex, data.other.soundex),
      row('Metaphone', data.word.metaphone, data.other.metaphone))),
      el('p', { class: 'meta' }, 'Soundex always keeps the first letter. Metaphone follows English sound rules (PH sounds like F).'),
      bucket(`Same Soundex as "${data.word.text}"`, data.soundexWords),
      bucket(`Same Metaphone as "${data.word.text}"`, data.metaphoneWords));
  } catch (error) {
    showError(result, error);
  }
}

// ---------- my fingerprint ----------
function table(headings, rows) {
  return el('div', { class: 'table-wrap' }, el('table', {},
    el('tr', {}, ...headings.map(h => el('th', {}, h))),
    ...rows.map(cells => el('tr', {}, ...cells.map(c => el('td', {}, String(c)))))));
}

async function fingerprintPage() {
  view.replaceChildren(el('h1', {}, 'My Fingerprint'));
  if (!profileId()) {
    view.append(el('p', {}, 'Pick a profile at the top to see what it has learned.'));
    return;
  }
  const data = await api('fingerprint?profile=' + profileId());
  if (!data.habits.length && !data.history.length) {
    view.append(el('p', {}, 'Nothing learned yet. Search a misspelling and click the word you meant.'));
    return;
  }
  view.append(el('h2', {}, 'Your habits'),
    table(['Habit', 'Times', 'Usual cost', 'Your cost'], data.habits.map(h =>
      [h.sentence, h.count, h.baseCost.toFixed(2), h.yourCost.toFixed(2)])),
    el('p', { class: 'meta' }, data.formula + '. A lower cost ranks matching words higher.'),
    el('h2', {}, 'Recent history'),
    table(['You typed', 'You meant', 'When'], data.history.map(h => [h.typed, h.chosen, h.when])),
    el('p', {}, el('button', { type: 'button', class: 'quiet', onclick: async () => {
      if (!confirm('Forget everything learned for this profile?')) return;
      await api('fingerprint?profile=' + profileId(), 'DELETE');
      route();
    } }, 'Reset fingerprint')));
}

// ---------- manage (add / edit / delete) ----------
const splitList = text => text.split(',').map(s => s.trim()).filter(Boolean);

function meaningFields(meaning = { partOfSpeech: 'noun', definition: '', examples: [] }) {
  const pos = el('select', {}, ...PARTS_OF_SPEECH.map(p => el('option', {}, p)));
  pos.value = meaning.partOfSpeech;
  const definition = el('textarea', { rows: 2, required: '' });
  definition.value = meaning.definition;
  const examples = el('textarea', { rows: 2 });
  examples.value = meaning.examples.join('\n');
  const box = el('fieldset', {}, el('legend', {}, 'Meaning'),
    el('label', {}, 'Part of speech ', pos),
    el('label', { class: 'field' }, 'Definition', definition),
    el('label', { class: 'field' }, 'Examples (one per line)', examples),
    el('button', { type: 'button', class: 'quiet', onclick: () => box.remove() }, 'Remove meaning'));
  box.read = () => ({ partOfSpeech: pos.value, definition: definition.value, examples: examples.value.split('\n') });
  return box;
}

async function managePage(word) {
  let entry = { meanings: [], categories: [], synonyms: [], antonyms: [] };
  const message = el('div');
  if (word) {
    try { entry = await api('words/' + enc(word)); } catch (error) { showError(message, error); word = null; }
  }
  const field = (label, value) => {
    const input = el('input');
    input.value = value || '';
    return { input, row: el('label', { class: 'field' }, label, input) };
  };
  const name = field('Word', entry.word);
  const phonetic = field('Pronunciation (optional)', entry.phonetic);
  const audio = field('Audio URL, https only (optional)', entry.audioUrl);
  const rank = field('Frequency rank, 1 = most common (optional)', entry.frequencyRank);
  const categories = field('Custom categories, comma separated', entry.categories.join(', '));
  const synonyms = field('Synonyms, comma separated', entry.synonyms.join(', '));
  const antonyms = field('Antonyms, comma separated', entry.antonyms.join(', '));
  const meanings = el('div', {}, ...(entry.meanings.length ? entry.meanings.map(m => meaningFields(m)) : [meaningFields()]));

  async function save(event) {
    event.preventDefault();
    const body = {
      word: name.input.value, phonetic: phonetic.input.value, audioUrl: audio.input.value,
      audioCredit: entry.audioCredit, frequencyRank: rank.input.value ? Number(rank.input.value) : null,
      categories: splitList(categories.input.value), synonyms: splitList(synonyms.input.value),
      antonyms: splitList(antonyms.input.value), meanings: [...meanings.children].map(box => box.read())
    };
    try {
      const saved = await api(word ? 'words/' + enc(word) : 'words', word ? 'PUT' : 'POST', body);
      location.hash = '#/search/' + enc(saved.word);
    } catch (error) {
      showError(message, error);
      message.scrollIntoView();
    }
  }

  const remove = word ? el('button', { type: 'button', class: 'quiet', onclick: async () => {
    if (!confirm(`Delete "${word}" for good?`)) return;
    try {
      await api('words/' + enc(word), 'DELETE');
      location.hash = '#/manage';
    } catch (error) { showError(message, error); }
  } }, 'Delete word') : null;

  const find = el('input', { placeholder: 'Word to edit or delete', required: '' });
  view.replaceChildren(el('h1', {}, word ? 'Edit "' + word + '"' : 'Add a word'),
    el('form', { class: 'row-actions', onsubmit: event => {
      event.preventDefault();
      location.hash = '#/manage/' + enc(find.value.trim().toLowerCase());
    } }, find, el('button', { class: 'quiet' }, 'Load'), word ? el('a', { href: '#/manage' }, 'Add a new word instead') : null),
    message,
    el('form', { class: 'card', onsubmit: save }, name.row, phonetic.row, audio.row, rank.row, meanings,
      el('button', { type: 'button', class: 'quiet', onclick: () => meanings.append(meaningFields()) }, '+ Another meaning'),
      categories.row, synonyms.row, antonyms.row,
      el('div', { class: 'row-actions' }, el('button', {}, word ? 'Save changes' : 'Add word'), remove)));
}

// ---------- routing: #/page/argument ----------
const pages = { search: searchPage, browse: browsePage, categories: categoriesPage,
  favorites: favoritesPage, lab: labPage, fingerprint: fingerprintPage, manage: managePage };

async function route() {
  const [, name = 'search', argument] = location.hash.split('/');
  const page = pages[name] || searchPage;
  for (const link of document.querySelectorAll('#nav a')) {
    link.classList.toggle('active', link.hash === '#/' + name);
  }
  try {
    await page(argument ? decodeURIComponent(argument) : undefined);
  } catch (error) {
    showError(view, error);
  }
}

profileSelect.addEventListener('change', () => { remember(profileId()); route(); });
document.getElementById('new-profile').addEventListener('click', async () => {
  const name = prompt('Name for the new profile:');
  if (!name) return;
  try {
    const profile = await api('profiles', 'POST', { name });
    await loadProfiles(profile.id);
    remember(profile.id);
    route();
  } catch (error) { alert(error.message); }
});
window.addEventListener('hashchange', route);
loadProfiles(remembered()).catch(error => alert(error.message)).then(route);
