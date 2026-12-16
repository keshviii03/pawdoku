import { h, svgEl } from './dom.js';
import { catSvg, heartSvg, pawSvg, starSvg, FURS } from './art.js';
import { fmtTime } from './format.js';

const root = () => document.getElementById('modal-root');

/** Opens a dialog. Returns close(). `dismissible` allows Esc / backdrop click. */
export function openModal(content, { dismissible = true, label = 'Dialog', tone = '' } = {}) {
  const previouslyFocused = document.activeElement;
  const dialog = h('div', { class: `modal ${tone}`, role: 'dialog', 'aria-modal': 'true', 'aria-label': label }, content);
  const backdrop = h('div', { class: 'backdrop' }, dialog);
  const close = () => {
    document.removeEventListener('keydown', onKey);
    backdrop.classList.add('leaving');
    setTimeout(() => backdrop.remove(), 180);
    if (previouslyFocused && previouslyFocused.focus) previouslyFocused.focus();
  };
  const onKey = (e) => { if (e.key === 'Escape' && dismissible) close(); };
  document.addEventListener('keydown', onKey);
  if (dismissible) backdrop.addEventListener('mousedown', (e) => { if (e.target === backdrop) close(); });
  root().append(backdrop);
  const first = dialog.querySelector('[data-autofocus]') || dialog.querySelector('button');
  if (first) first.focus();
  return close;
}

export function confirmDialog({ title, body, confirmText, cancelText = 'Keep playing', danger = false }) {
  return new Promise((resolve) => {
    let close;
    const done = (value) => { close(); resolve(value); };
    close = openModal([
      h('h2', {}, title),
      h('p', { class: 'modal-body' }, body),
      h('div', { class: 'modal-actions' },
        h('button', { class: 'btn ghost', 'data-autofocus': true, onClick: () => done(false) }, cancelText),
        h('button', { class: `btn ${danger ? 'danger' : 'primary'}`, onClick: () => done(true) }, confirmText)),
    ], { label: title, dismissible: false });
  });
}

function confetti() {
  const colors = ['#FF9EC0', '#B9A4F2', '#9CCBFF', '#FFBE8A', '#A6E8C1', '#FFC93C'];
  return h('div', { class: 'confetti', 'aria-hidden': 'true' },
    Array.from({ length: 44 }, (_, i) => h('i', {
      style: {
        left: `${(i * 97) % 100}%`,
        background: colors[i % colors.length],
        '--delay': `${(i % 11) * 0.09}s`,
        '--dur': `${2.4 + (i % 7) * 0.25}s`,
        '--drift': `${((i * 37) % 80) - 40}px`,
      },
    })));
}

export function showVictory(state, { onAgain, onMenu }) {
  let close;
  const stars = h('div', { class: 'victory-stars', 'aria-label': `${state.stars} out of 3 stars` },
    [1, 2, 3].map((n) => h('span', { class: `vstar ${n <= state.stars ? 'earned' : ''}`, style: { '--i': n }, html: starSvg(n <= state.stars) })));
  const facts = h('dl', { class: 'facts' },
    fact('Time', fmtTime(state.elapsedMs)),
    fact('Difficulty', state.difficultyLabel),
    fact('Cats placed', `${state.cats.length} / ${state.catsRequired}`),
    fact('Mistakes', String(state.mistakes)),
    fact('Undo Paws', String(state.undoPaws)));
  close = openModal([
    confetti(),
    h('div', { class: 'modal-cat', html: catSvg(FURS[1]) }),
    h('h2', {}, 'Every cat found a corner!'),
    h('p', { class: 'modal-body' }, 'You solved the puzzle. Meow-velous work.'),
    stars,
    facts,
    state.undoPawAwarded
      ? h('div', { class: 'reward', role: 'status' }, h('span', { html: pawSvg('#FF9EC0') }), '+1 Undo Paw Unlocked!')
      : state.stars < 3 ? h('p', { class: 'hint' }, 'Finish under the 3-star time to earn an Undo Paw.') : null,
    h('div', { class: 'modal-actions' },
      h('button', { class: 'btn ghost', onClick: () => { close(); onMenu(); } }, 'Main menu'),
      h('button', { class: 'btn primary', 'data-autofocus': true, onClick: () => { close(); onAgain(); } }, 'Play again')),
  ], { dismissible: false, label: 'You won', tone: 'victory' });
}

export function showGameOver(state, { onRetry, onMenu }) {
  let close;
  close = openModal([
    h('div', { class: 'modal-cat', html: catSvg('#D9CCF5', { sad: true }) }),
    h('h2', {}, 'Out of hearts'),
    h('p', { class: 'modal-body' }, 'The cats scattered. Give it another try!'),
    h('div', { class: 'lost-hearts', html: [0, 1, 2].map(() => heartSvg(false)).join('') }),
    h('dl', { class: 'facts' },
      fact('Difficulty', state.difficultyLabel),
      fact('Progress', `${state.cats.length} / ${state.catsRequired} cats`),
      fact('Time played', fmtTime(state.elapsedMs))),
    h('div', { class: 'modal-actions' },
      h('button', { class: 'btn ghost', onClick: () => { close(); onMenu(); } }, 'Main menu'),
      h('button', { class: 'btn primary', 'data-autofocus': true, onClick: () => { close(); onRetry(); } }, 'Retry')),
  ], { dismissible: false, label: 'Game over', tone: 'gameover' });
}

function fact(label, value) {
  return h('div', {}, h('dt', {}, label), h('dd', {}, value));
}
