import { h } from './dom.js';
import { catSvg, heartSvg, pawSvg, starSvg, FURS } from './art.js';
import { REGION_COLORS } from './game.js';
import { fmtTime, fmtSeconds, plural } from './format.js';

const THEMES = {
  KITTEN: { cls: 'kitten', tagline: 'A gentle start for new paws', blurb: 'Small board, friendly territories. Perfect for learning the rules.' },
  ALLEY_CAT: { cls: 'alley', tagline: 'Sharper wits, tighter corners', blurb: 'More territories, more neighbours to avoid. Mind the diagonals.' },
  LION: { cls: 'lion', tagline: 'For the proudest puzzlers', blurb: 'A big 10×10 pride to settle. Save your Undo Paws for this one.' },
};

function markBadge() {
  return h('img', { class: 'brand-mark', src: '/img/pawdoku-mark.svg', alt: '', width: 48, height: 48 });
}

function heroMosaic() {
  // Decorative only: coloured tiles with a few sleepy cats (not a playable board).
  const tiles = [
    [0, null], [1, 0], [2, null],
    [3, 3], [4, null], [5, 1],
    [6, null], [7, 4], [8, null],
  ];
  return h('div', { class: 'mosaic', 'aria-hidden': 'true' },
    tiles.map(([color, fur], i) => h('div', {
      class: `mosaic-tile t${i}`, style: { background: REGION_COLORS[color] },
      html: fur === null ? '' : catSvg(FURS[fur]),
    })));
}

function mini(n, regionOf, content) {
  return h('div', { class: 'mini', style: { '--n': n }, 'aria-hidden': 'true' },
    Array.from({ length: n * n }, (_, i) => {
      const r = Math.floor(i / n);
      const c = i % n;
      const mark = content(r, c);
      return h('span', { class: `mini-cell ${mark === 'x' ? 'x' : ''}`, style: { background: REGION_COLORS[regionOf(r, c)] },
        html: mark === 'cat' ? catSvg('#FFE2B8') : mark === 'x' ? '×' : '' });
    }));
}

function rules() {
  const quadrant = (r, c) => (r < 2 ? 0 : 2) + (c < 2 ? 0 : 1);
  const cats4 = new Set(['0:1', '1:3', '2:0', '3:2']);
  return [
    { title: 'One cat per territory', text: 'Each coloured territory holds exactly one cat. No more, no fewer.',
      art: mini(4, (r, c) => quadrant(r, c) * 2, (r, c) => (cats4.has(`${r}:${c}`) ? 'cat' : '')) },
    { title: 'One per row and column', text: 'No two cats may share a horizontal row or a vertical column.',
      art: mini(4, () => 2, (r, c) => (r === 1 && c === 1 ? 'cat' : (r === 1 || c === 1) ? 'x' : '')) },
    { title: 'Personal space', text: 'Cats can’t touch, not even diagonally. All eight tiles around a cat are off limits.',
      art: mini(3, () => 0, (r, c) => (r === 1 && c === 1 ? 'cat' : 'x')) },
    { title: 'Three hearts', text: 'A wrong tile costs a heart. Lose all three and the game is over. Undo Paws win a heart back.',
      art: h('div', { class: 'hearts-art', html: [1, 1, 0].map((f) => heartSvg(!!f)).join('') }) },
  ];
}

export function renderMenu(root, { profile, difficulties, selected, onPlay }) {
  const byId = Object.fromEntries(difficulties.map((d) => [d.id, d]));
  let current = selected;
  const heroBtn = h('button', { class: 'btn primary big', type: 'button', onClick: () => onPlay(current) });
  const setHero = () => { heroBtn.textContent = `Play now · ${byId[current].label}`; };
  const cardEls = {};

  const select = (id) => {
    current = id;
    Object.entries(cardEls).forEach(([k, el]) => {
      el.classList.toggle('selected', k === id);
      el.setAttribute('aria-pressed', String(k === id));
    });
    setHero();
  };

  const cards = difficulties.map((d) => {
    const t = THEMES[d.id];
    const best = profile.bestTimesMs[d.id];
    const card = h('article', { class: `card diff ${t.cls}`, tabindex: 0, role: 'button', 'aria-pressed': 'false',
      onClick: () => select(d.id),
      onKeydown: (e) => { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); select(d.id); } } },
      h('div', { class: 'diff-cat', html: catSvg(FURS[d.id === 'KITTEN' ? 4 : d.id === 'ALLEY_CAT' ? 2 : 1]) }),
      h('h3', {}, d.label),
      h('p', { class: 'tagline' }, t.tagline),
      h('p', { class: 'blurb' }, t.blurb),
      h('ul', { class: 'specs' },
        h('li', {}, h('b', {}, `${d.size}×${d.size}`), ' grid'),
        h('li', {}, h('b', {}, d.cats), ` ${plural(d.cats, 'cat')}`)),
      h('ul', { class: 'thresholds', 'aria-label': 'Star times' },
        threshold(3, `under ${fmtSeconds(d.threeStarSeconds)}`),
        threshold(2, `${fmtSeconds(d.threeStarSeconds)}–${fmtSeconds(d.twoStarSeconds)}`),
        threshold(1, `over ${fmtSeconds(d.twoStarSeconds)}`)),
      h('p', { class: 'best' }, best ? `Best time ${fmtTime(best)}` : 'No best time yet'),
      h('button', { class: 'btn card-play', type: 'button', onClick: (e) => { e.stopPropagation(); select(d.id); onPlay(d.id); } }, `Play ${d.label}`));
    cardEls[d.id] = card;
    return card;
  });

  const stat = (label, value, icon) => h('div', { class: 'stat-tile' }, icon ? h('span', { class: 'stat-icon', html: icon }) : null,
    h('b', {}, value), h('span', {}, label));
  const winRate = profile.gamesPlayed ? `${Math.round(profile.winRate * 100)}%` : '–';

  root.append(
    h('div', { class: 'menu' },
      h('header', { class: 'topbar' },
        h('a', { class: 'brand', href: '/', 'aria-label': 'Pawdoku home' }, markBadge(), h('span', { class: 'wordmark' }, 'Pawdoku')),
        h('div', { class: 'top-stats' },
          h('span', { class: 'chip-stat', title: 'Total stars earned' }, h('span', { html: starSvg(true) }), h('b', {}, profile.totalStars)),
          h('span', { class: 'chip-stat', title: 'Undo Paws available' }, h('span', { html: pawSvg('#FF9EC0') }), h('b', {}, profile.undoPaws)),
          h('a', { class: 'btn ghost small', href: '#how-to-play' }, 'How to play'))),

      h('section', { class: 'hero' },
        h('div', { class: 'hero-copy' },
          h('div', { class: 'hero-logo', role: 'img', 'aria-label': 'Pawdoku' },
            h('img', { class: 'hero-mark', src: '/img/pawdoku-mark.svg', alt: '' }),
            h('div', {}, h('span', { class: 'hero-wordmark' }, 'Pawdoku'), h('span', { class: 'hero-tag' }, 'one cat, one corner, one answer'))),
          h('h1', {}, 'Give every cat a corner of its own.'),
          h('p', { class: 'lead' },
            'Pawdoku is a logic puzzle in the spirit of Sudoku. Settle one cat in every coloured territory, but keep them apart: cats hate close neighbours.'),
          h('div', { class: 'hero-actions' }, heroBtn,
            h('span', { class: 'hero-note' }, `${profile.totalStars} ${plural(profile.totalStars, 'star')} · ${profile.undoPaws} Undo ${plural(profile.undoPaws, 'Paw')}`))),
        heroMosaic()),

      h('section', { class: 'section', id: 'levels' },
        h('h2', {}, 'Choose your territory'),
        h('p', { class: 'section-lead' }, 'Finish under the 3-star time to earn an Undo Paw. Save them for the big boards.'),
        h('div', { class: 'cards' }, cards)),

      h('section', { class: 'section', id: 'stats' },
        h('h2', {}, 'Your paw prints'),
        h('div', { class: 'stat-grid' },
          stat('Total stars', profile.totalStars, starSvg(true)),
          stat('Undo Paws', profile.undoPaws, pawSvg('#FF9EC0')),
          stat('Games played', profile.gamesPlayed),
          stat('Puzzles solved', profile.gamesWon),
          stat('Win rate', winRate),
          stat('3-star wins', profile.threeStarWins),
          stat('Paws earned / used', `${profile.undoPawsEarned} / ${profile.undoPawsUsed}`),
          stat('Time played', fmtTime(profile.totalPlayTimeMs))),
        h('ul', { class: 'best-times' }, difficulties.map((d) => {
          const best = profile.bestTimesMs[d.id];
          return h('li', {}, h('span', {}, d.label), h('b', {}, best ? fmtTime(best) : '–'));
        }))),

      h('section', { class: 'section', id: 'how-to-play' },
        h('h2', {}, 'How to play'),
        h('p', { class: 'section-lead' }, 'Place exactly one cat for every row of the board while following four rules.'),
        h('div', { class: 'rules' }, rules().map((r) => h('article', { class: 'rule' }, r.art, h('h3', {}, r.title), h('p', {}, r.text)))),
        h('div', { class: 'controls' },
          h('h3', {}, 'Controls'),
          h('dl', {},
            h('div', {}, h('dt', {}, 'Click'), h('dd', {}, 'Mark a tile with ✕ when you think a cat can’t go there. Click again to remove it.')),
            h('div', {}, h('dt', {}, 'Right-click or double-click'), h('dd', {}, 'Place a cat. The server checks it straight away.')),
            h('div', {}, h('dt', {}, 'Touch screens'), h('dd', {}, 'Press and hold a tile to place a cat, or switch the tap tool under the board.')),
            h('div', {}, h('dt', {}, 'Grey ×'), h('dd', {}, 'Filled in for you around every cat: its row, column, territory and eight neighbours.')),
            h('div', {}, h('dt', {}, 'Undo Paw'), h('dd', {}, 'Spend one to restore a lost heart and clear your last mistake. Earn one by solving a puzzle with 3 stars.')),
            h('div', {}, h('dt', {}, 'Stars'), h('dd', {}, 'The faster you finish, the more stars you get. The gold, silver and bronze timer shows where you stand.'))))),

      h('footer', { class: 'footer' }, h('span', { html: pawSvg('#B9A4F2') }), 'Pawdoku. Made for cat people and puzzle people.')));

  select(current);
}

function threshold(stars, text) {
  return h('li', {}, h('span', { class: 'stars', html: [1, 2, 3].map((n) => starSvg(n <= stars)).join('') }), h('span', {}, text));
}
