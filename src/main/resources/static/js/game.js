import { h } from './dom.js';
import { api, ApiError } from './api.js';
import { GameSocket } from './socket.js';
import { catSvg, heartSvg, pawSvg, medalSvg, FURS } from './art.js';
import { fmtTime, fmtSeconds } from './format.js';
import { toast } from './toast.js';
import { confirmDialog, showVictory, showGameOver } from './modal.js';

// Ten pastel territory colours (a board never needs more than ten).
export const REGION_COLORS = ['#FFC2D9', '#CDB8FF', '#B5DCFF', '#FFD0A6', '#BDF2CC',
  '#FFF3A8', '#FFA9A0', '#9FE6E1', '#D5E8A0', '#E7CFAE'];

const key = (r, c) => `${r}:${c}`;
const LONG_PRESS_MS = 450;
const MARK_STORE = 'pawdoku.marks.';
const SYNC_CODES = new Set(['PAUSED', 'GAME_OVER', 'ALREADY_TRIED', 'ALREADY_OCCUPIED', 'NOTHING_TO_UNDO']);

export class GameScreen {
  /**
   * @param root     element to render into
   * @param initial  GameStateDto from the server
   * @param handlers { onMenu(), onPlayAgain(difficultyId) }
   */
  constructor(root, initial, handlers) {
    this.root = root;
    this.handlers = handlers;
    this.state = null;
    this.busy = false;
    this.leaving = false;
    this.endHandled = false;
    this.tool = 'mark';
    this.suppressClick = false;
    this.ignoreContextUntil = 0;
    this.manual = this.loadMarks(initial.gameId);
    this.cellState = new Map();
    this.build(initial);
    this.apply(initial);
    this.timer = setInterval(() => this.tick(), 250);
    this.socket = new GameSocket(initial.gameId, (event) => this.apply(event.state));
    this.pruneOldMarks(initial.gameId);
  }

  destroy() {
    this.leaving = true;
    clearInterval(this.timer);
    clearTimeout(this.endTimer);
    if (this.socket) this.socket.close();
  }

  // ------------------------------------------------------------------ construction

  build(state) {
    const n = state.size;
    this.cells = [];
    this.board = h('div', {
      class: 'board', role: 'grid', 'aria-label': `${state.difficultyLabel} board, ${n} by ${n}`,
      style: { '--n': n },
    });
    for (let r = 0; r < n; r++) {
      for (let c = 0; c < n; c++) {
        const region = state.regions[r][c];
        const edges = [];
        if (r === 0 || state.regions[r - 1][c] !== region) edges.push('bt');
        if (r === n - 1 || state.regions[r + 1][c] !== region) edges.push('bb');
        if (c === 0 || state.regions[r][c - 1] !== region) edges.push('bl');
        if (c === n - 1 || state.regions[r][c + 1] !== region) edges.push('br');
        const cell = h('button', {
          type: 'button', role: 'gridcell', class: `cell ${edges.join(' ')}`,
          style: { '--rc': REGION_COLORS[region % REGION_COLORS.length] },
          'data-r': r, 'data-c': c, 'data-region': region,
        }, h('span', { class: 'sprite' }));
        this.cells.push(cell);
        this.board.append(cell);
      }
    }
    this.bindBoard();

    this.timeEl = h('span', { class: 'time' }, '0:00');
    this.medalEl = h('span', { class: 'medal' });
    this.tierLabel = h('span', { class: 'tier-label' });
    this.tierBar = h('i');
    this.heartsEl = h('div', { class: 'hearts', role: 'img' });
    this.catCounter = h('span', { class: 'count' }, `0 / ${state.catsRequired}`);
    this.pawCount = h('span', { class: 'paw-count' }, '0');
    this.undoBtn = h('button', { class: 'paw-btn', type: 'button', onClick: () => this.undo(), title: 'Spend an Undo Paw to take back your last mistake' },
      h('span', { html: pawSvg('#FF9EC0') }), h('span', { class: 'paw-text' }, 'Undo', this.pawCount));
    this.pauseBtn = h('button', { class: 'btn ghost small', type: 'button', onClick: () => this.togglePause() }, 'Pause');
    this.pausedOverlay = h('div', { class: 'paused-overlay', hidden: true },
      h('div', { class: 'paused-card' }, h('h2', {}, 'Paused'), h('p', {}, 'The clock is stopped and the board is hidden.'),
        h('button', { class: 'btn primary', type: 'button', onClick: () => this.togglePause() }, 'Resume')));

    this.toolMark = h('button', { class: 'tool active', type: 'button', onClick: () => this.setTool('mark') }, h('b', {}, '✕'), ' Mark');
    this.toolCat = h('button', { class: 'tool', type: 'button', onClick: () => this.setTool('cat') }, h('span', { class: 'tool-cat', html: catSvg('#FFE2B8') }), ' Cat');

    this.root.append(
      h('section', { class: 'game' },
        h('header', { class: 'hud' },
          h('div', { class: 'hud-top' },
            h('button', { class: 'btn ghost small', type: 'button', onClick: () => this.exit() }, '← Menu'),
            h('span', { class: `pill diff-${state.difficulty.toLowerCase()}` }, `${state.difficultyLabel} · ${n}×${n}`),
            this.pauseBtn),
          h('div', { class: 'hud-main' },
            h('div', { class: 'timer-card' },
              h('div', { class: 'timer-row' }, this.medalEl, this.timeEl, this.tierLabel),
              h('div', { class: 'tier-bar', 'aria-hidden': 'true' }, this.tierBar)),
            h('div', { class: 'stat' }, h('span', { class: 'stat-label' }, 'Hearts'), this.heartsEl),
            h('div', { class: 'stat' }, h('span', { class: 'stat-label' }, 'Cats'),
              h('span', { class: 'cat-count' }, h('span', { class: 'mini-cat', html: catSvg('#FFE2B8') }), this.catCounter)),
            this.undoBtn)),
        h('div', { class: 'board-wrap' }, this.board, this.pausedOverlay),
        h('footer', { class: 'help' },
          h('p', {}, h('b', {}, 'Click'), ' a tile to mark it ✕. ', h('b', {}, 'Right-click'), ' or ', h('b', {}, 'double-click'), ' to place a cat.'),
          h('p', { class: 'help-touch' }, 'On a touch screen, switch tool below or press and hold a tile to place a cat.'),
          h('div', { class: 'tools', role: 'group', 'aria-label': 'Tap action' }, this.toolMark, this.toolCat),
          h('p', { class: 'legend' },
            h('span', { class: 'chip manual-chip' }, '✕'), ' your mark   ',
            h('span', { class: 'chip auto-chip' }, '×'), ' filled in for you   ',
            h('span', { class: 'chip wrong-chip' }, '!'), ' mistake'))));
  }

  bindBoard() {
    const rc = (e) => {
      const el = e.target.closest('.cell');
      return el ? [Number(el.dataset.r), Number(el.dataset.c)] : null;
    };
    this.board.addEventListener('click', (e) => {
      const pos = rc(e);
      if (!pos) return;
      if (this.suppressClick) { this.suppressClick = false; return; }
      if (this.tool === 'cat') this.place(...pos); else this.toggleMark(...pos);
    });
    this.board.addEventListener('dblclick', (e) => {
      const pos = rc(e);
      if (pos && this.tool === 'mark') this.place(...pos);
    });
    this.board.addEventListener('contextmenu', (e) => {
      e.preventDefault(); // never show the browser menu over the board
      const pos = rc(e);
      if (pos && performance.now() > this.ignoreContextUntil) this.place(...pos);
    });
    // Touch: press and hold to place a cat.
    let pressTimer = null;
    let origin = null;
    const cancelPress = () => { clearTimeout(pressTimer); pressTimer = null; };
    this.board.addEventListener('pointerdown', (e) => {
      if (e.pointerType === 'mouse') return;
      const pos = rc(e);
      if (!pos) return;
      origin = { x: e.clientX, y: e.clientY };
      cancelPress();
      pressTimer = setTimeout(() => {
        this.suppressClick = true;
        this.ignoreContextUntil = performance.now() + 900;
        setTimeout(() => { this.suppressClick = false; }, 900);
        if (navigator.vibrate) navigator.vibrate(15);
        this.place(...pos);
      }, LONG_PRESS_MS);
    });
    this.board.addEventListener('pointermove', (e) => {
      if (pressTimer && origin && Math.hypot(e.clientX - origin.x, e.clientY - origin.y) > 10) cancelPress();
    });
    ['pointerup', 'pointercancel', 'pointerleave'].forEach((t) => this.board.addEventListener(t, cancelPress));
    // Keyboard: arrows move, Enter/Space follow the tool, C places a cat, X marks.
    this.board.addEventListener('keydown', (e) => {
      const el = e.target.closest('.cell');
      if (!el) return;
      const n = this.state.size;
      let r = Number(el.dataset.r);
      let c = Number(el.dataset.c);
      const moves = { ArrowUp: [-1, 0], ArrowDown: [1, 0], ArrowLeft: [0, -1], ArrowRight: [0, 1] };
      if (moves[e.key]) {
        e.preventDefault();
        r = Math.min(n - 1, Math.max(0, r + moves[e.key][0]));
        c = Math.min(n - 1, Math.max(0, c + moves[e.key][1]));
        this.cells[r * n + c].focus();
      } else if (e.key === 'c' || e.key === 'C') { e.preventDefault(); this.place(r, c); }
      else if (e.key === 'x' || e.key === 'X') { e.preventDefault(); this.toggleMark(r, c); }
    });
  }

  // ------------------------------------------------------------------ state + rendering

  apply(state) {
    if (this.leaving) return;
    if (this.state && state.version < this.state.version) return; // stale event
    const before = new Set((this.state?.cats || []).map((c) => key(c.row, c.col)));
    this.newCats = new Set(state.cats.map((c) => key(c.row, c.col)).filter((k) => !before.has(k)));
    this.state = state;
    this.recvAt = performance.now();
    this.render();
    this.tick();
    if (state.status !== 'IN_PROGRESS' && !this.endHandled) this.handleEnd(state);
  }

  autoMarks() {
    const { size: n, regions, cats } = this.state;
    const auto = new Set();
    for (const cat of cats) {
      for (let i = 0; i < n; i++) { auto.add(key(cat.row, i)); auto.add(key(i, cat.col)); }
      const region = regions[cat.row][cat.col];
      for (let r = 0; r < n; r++) for (let c = 0; c < n; c++) if (regions[r][c] === region) auto.add(key(r, c));
      for (let dr = -1; dr <= 1; dr++) {
        for (let dc = -1; dc <= 1; dc++) {
          const r = cat.row + dr;
          const c = cat.col + dc;
          if (r >= 0 && r < n && c >= 0 && c < n) auto.add(key(r, c));
        }
      }
    }
    cats.forEach((cat) => auto.delete(key(cat.row, cat.col)));
    return auto;
  }

  render() {
    const s = this.state;
    const n = s.size;
    const cats = new Set(s.cats.map((c) => key(c.row, c.col)));
    const wrong = new Set(s.wrongCells.map((c) => key(c.row, c.col)));
    const auto = this.autoMarks();
    this.catSet = cats;
    this.wrongSet = wrong;

    this.cells.forEach((el, i) => {
      const r = Math.floor(i / n);
      const c = i % n;
      const k = key(r, c);
      const kind = cats.has(k) ? 'cat' : wrong.has(k) ? 'wrong' : 'empty';
      if (this.cellState.get(k) !== kind) {
        const sprite = el.firstChild;
        const fur = FURS[(r * 3 + c * 5) % FURS.length];
        sprite.innerHTML = kind === 'cat' ? catSvg(fur) : kind === 'wrong' ? catSvg('#E4DCEF', { sad: true }) : '';
        this.cellState.set(k, kind);
        el.dataset.s = kind;
        if (kind === 'cat' && this.newCats.has(k)) {
          el.classList.add('pop');
          setTimeout(() => el.classList.remove('pop'), 600);
        }
      }
      const isManual = kind === 'empty' && this.manual.has(k);
      el.classList.toggle('manual', isManual);
      el.classList.toggle('auto', kind === 'empty' && !isManual && auto.has(k));
      el.classList.toggle('is-cat', kind === 'cat');
      el.classList.toggle('is-wrong', kind === 'wrong');
      el.setAttribute('aria-label',
        `Row ${r + 1}, column ${c + 1}, territory ${Number(el.dataset.region) + 1}: ` +
        (kind === 'cat' ? 'cat' : kind === 'wrong' ? 'wrong guess' : isManual ? 'marked' : auto.has(k) ? 'unavailable' : 'empty'));
    });

    this.board.classList.toggle('won', s.status === 'WON');
    this.board.classList.toggle('over', s.status !== 'IN_PROGRESS');
    this.pausedOverlay.hidden = !s.paused;
    this.board.classList.toggle('hidden-board', s.paused);
    this.pauseBtn.textContent = s.paused ? 'Resume' : 'Pause';
    this.pauseBtn.disabled = s.status !== 'IN_PROGRESS';

    const prevHearts = this.heartsEl.dataset.hearts;
    this.heartsEl.innerHTML = Array.from({ length: s.maxHearts }, (_, i) => heartSvg(i < s.hearts)).join('');
    this.heartsEl.dataset.hearts = String(s.hearts);
    this.heartsEl.setAttribute('aria-label', `${s.hearts} of ${s.maxHearts} hearts left`);
    if (prevHearts !== undefined && Number(prevHearts) !== s.hearts) {
      const idx = Math.min(Number(prevHearts), s.hearts); // heart that changed
      const target = this.heartsEl.children[idx];
      if (target) target.classList.add(s.hearts < Number(prevHearts) ? 'hurt' : 'healed');
    }

    this.catCounter.textContent = `${s.cats.length} / ${s.catsRequired}`;
    this.pawCount.textContent = `×${s.undoPaws}`;
    this.undoBtn.classList.toggle('ready', s.wrongCells.length > 0 && s.undoPaws > 0 && s.status === 'IN_PROGRESS');
    this.undoBtn.classList.toggle('empty', s.undoPaws === 0);
  }

  elapsed() {
    const s = this.state;
    if (!s) return 0;
    if (s.status !== 'IN_PROGRESS' || s.paused) return s.elapsedMs;
    return s.elapsedMs + (performance.now() - this.recvAt);
  }

  /** Timer + gold/silver/bronze indicator. */
  tick() {
    const s = this.state;
    if (!s) return;
    const ms = this.elapsed();
    this.timeEl.textContent = fmtTime(ms);
    const seconds = Math.floor(ms / 1000);
    const t3 = s.threeStarSeconds;
    const t2 = s.twoStarSeconds;
    let tier;
    let fraction;
    let label;
    if (seconds < t3) {
      tier = 'gold'; fraction = (t3 * 1000 - ms) / (t3 * 1000); label = `3★ until ${fmtSeconds(t3)}`;
    } else if (seconds <= t2) {
      tier = 'silver'; fraction = ((t2 + 1) * 1000 - ms) / ((t2 + 1 - t3) * 1000); label = `2★ until ${fmtSeconds(t2)}`;
    } else {
      tier = 'bronze'; fraction = 1; label = '1★ finish';
    }
    if (this.tier !== tier) {
      this.tier = tier;
      this.medalEl.innerHTML = medalSvg(tier);
      this.tierLabel.textContent = label;
      this.root.querySelector('.timer-card').dataset.tier = tier;
    } else if (this.tierLabel.textContent !== label) {
      this.tierLabel.textContent = label;
    }
    this.tierBar.style.width = `${Math.max(0, Math.min(1, fraction)) * 100}%`;
  }

  // ------------------------------------------------------------------ actions

  isPlayable() {
    return this.state && this.state.status === 'IN_PROGRESS' && !this.state.paused && !this.leaving;
  }

  setTool(tool) {
    this.tool = tool;
    this.toolMark.classList.toggle('active', tool === 'mark');
    this.toolCat.classList.toggle('active', tool === 'cat');
  }

  toggleMark(r, c) {
    if (!this.isPlayable()) return;
    const k = key(r, c);
    if (this.catSet.has(k) || this.wrongSet.has(k)) return;
    if (this.manual.has(k)) this.manual.delete(k); else this.manual.add(k);
    this.saveMarks();
    this.render();
  }

  async place(r, c) {
    if (this.busy || !this.isPlayable()) return;
    const k = key(r, c);
    if (this.catSet.has(k)) { toast('There’s already a cat on that tile.', 'info'); return; }
    if (this.wrongSet.has(k)) { toast('You already tried that tile. Use an Undo Paw to take it back.', 'warn'); return; }
    const el = this.cells[r * this.state.size + c];
    this.busy = true;
    el.classList.add('pending');
    try {
      const res = await api.placeCat(this.state.gameId, r, c);
      if (res.correct) { this.manual.delete(k); this.saveMarks(); }
      this.apply(res.state);
      if (res.outcome === 'WRONG' || res.outcome === 'LOST') {
        el.classList.add('shake');
        setTimeout(() => el.classList.remove('shake'), 500);
        toast(res.message, 'warn', 3600);
      } else if (res.outcome === 'CORRECT') {
        toast(res.message, 'success');
      }
    } catch (e) {
      await this.handleError(e);
    } finally {
      this.busy = false;
      el.classList.remove('pending');
    }
  }

  async undo() {
    if (this.busy || !this.isPlayable()) return;
    const s = this.state;
    if (s.wrongCells.length === 0) { toast('Nothing to undo. An Undo Paw takes back a wrong tile.', 'info'); return; }
    if (s.undoPaws <= 0) { toast('No Undo Paws left. Finish a puzzle with 3 stars to earn one.', 'warn', 3600); return; }
    this.busy = true;
    try {
      const res = await api.undo(s.gameId);
      this.apply(res.state);
      toast(res.message, 'success');
    } catch (e) {
      await this.handleError(e);
    } finally {
      this.busy = false;
    }
  }

  async togglePause() {
    if (this.busy || !this.state || this.state.status !== 'IN_PROGRESS') return;
    this.busy = true;
    try {
      const next = this.state.paused ? await api.resume(this.state.gameId) : await api.pause(this.state.gameId);
      this.apply(next);
    } catch (e) {
      await this.handleError(e);
    } finally {
      this.busy = false;
    }
  }

  async exit() {
    if (this.state.status !== 'IN_PROGRESS') { this.handlers.onMenu(); return; }
    const leave = await confirmDialog({
      title: 'Leave this game?',
      body: 'Your current puzzle will be abandoned and its progress lost.',
      confirmText: 'Abandon game', cancelText: 'Keep playing', danger: true,
    });
    if (!leave) return;
    try {
      await api.abandon(this.state.gameId);
    } catch (e) {
      if (!(e instanceof ApiError) || e.code !== 'GAME_NOT_FOUND') { toast(e.message, 'error'); return; }
    }
    this.clearMarks();
    this.handlers.onMenu();
  }

  async handleError(e) {
    const message = e instanceof ApiError ? e.message : 'Something unexpected happened.';
    toast(message, 'error', 3600);
    if (e instanceof ApiError && e.code === 'GAME_NOT_FOUND') { this.handlers.onMenu(); return; }
    if (e instanceof ApiError && SYNC_CODES.has(e.code)) {
      try { this.apply(await api.state(this.state.gameId)); } catch { /* keep current view */ }
    }
  }

  handleEnd(state) {
    this.endHandled = true;
    this.clearMarks();
    const delay = state.status === 'WON' ? 900 : 700;
    this.endTimer = setTimeout(() => {
      if (this.leaving) return;
      if (state.status === 'WON') {
        showVictory(this.state, {
          onAgain: () => this.handlers.onPlayAgain(state.difficulty),
          onMenu: () => this.handlers.onMenu(),
        });
      } else if (state.status === 'LOST') {
        showGameOver(this.state, {
          onRetry: () => this.handlers.onPlayAgain(state.difficulty),
          onMenu: () => this.handlers.onMenu(),
        });
      } else {
        this.handlers.onMenu(); // abandoned elsewhere (another tab)
      }
    }, delay);
  }

  // ------------------------------------------------------------------ manual marks (browser-only convenience)

  loadMarks(gameId) {
    try { return new Set(JSON.parse(localStorage.getItem(MARK_STORE + gameId) || '[]')); } catch { return new Set(); }
  }

  saveMarks() {
    try { localStorage.setItem(MARK_STORE + this.state.gameId, JSON.stringify([...this.manual])); } catch { /* storage unavailable */ }
  }

  clearMarks() {
    try { localStorage.removeItem(MARK_STORE + this.state.gameId); } catch { /* ignore */ }
  }

  pruneOldMarks(currentId) {
    try {
      Object.keys(localStorage)
        .filter((k) => k.startsWith(MARK_STORE) && k !== MARK_STORE + currentId)
        .forEach((k) => localStorage.removeItem(k));
    } catch { /* ignore */ }
  }
}
