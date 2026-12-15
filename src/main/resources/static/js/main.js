import { h, clear } from './dom.js';
import { api, setBusyListener } from './api.js';
import { renderMenu } from './menu.js';
import { GameScreen } from './game.js';
import { toast } from './toast.js';

const app = document.getElementById('app');
const ctx = { difficulties: [], profile: null, selected: 'KITTEN', screen: null, starting: false };

setBusyListener((on) => document.body.classList.toggle('busy', on));

function leaveGame() {
  if (ctx.screen) { ctx.screen.destroy(); ctx.screen = null; }
  document.getElementById('modal-root').replaceChildren();
}

function showMenu() {
  leaveGame();
  clear(app);
  window.scrollTo(0, 0);
  document.body.dataset.view = 'menu';
  renderMenu(app, { profile: ctx.profile, difficulties: ctx.difficulties, selected: ctx.selected, onPlay: play });
}

function showGame(state) {
  leaveGame();
  clear(app);
  window.scrollTo(0, 0);
  document.body.dataset.view = 'game';
  ctx.selected = state.difficulty;
  ctx.screen = new GameScreen(app, state, { onMenu: backToMenu, onPlayAgain: play });
}

async function backToMenu() {
  try { ctx.profile = await api.profile(); } catch (e) { toast(e.message, 'error'); }
  showMenu();
}

async function play(difficulty) {
  if (ctx.starting) return;
  ctx.starting = true;
  ctx.selected = difficulty;
  if (difficulty === 'LION') toast('Brewing a big 10×10 board…', 'info', 1800);
  try {
    const state = await api.start(difficulty);
    showGame(state);
  } catch (e) {
    toast(e.message, 'error', 4000);
  } finally {
    ctx.starting = false;
  }
}

function showFatal(error) {
  clear(app);
  app.append(h('main', { class: 'fatal' },
    h('img', { src: '/img/pawdoku-mark.svg', alt: '', width: 96, height: 96 }),
    h('h1', {}, 'The cats can’t find the server'),
    h('p', {}, error.message || 'Something went wrong while loading Pawdoku.'),
    h('button', { class: 'btn primary', type: 'button', onClick: boot }, 'Try again')));
}

async function boot() {
  try {
    // Profile first: it creates the player cookie that every later call relies on.
    ctx.profile = await api.profile();
    ctx.difficulties = await api.difficulties();
    const active = await api.active();   // resume an unfinished game after a refresh
    if (active) showGame(active); else showMenu();
  } catch (e) {
    showFatal(e);
  }
}

boot();
