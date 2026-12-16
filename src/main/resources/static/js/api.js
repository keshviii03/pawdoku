export class ApiError extends Error {
  constructor(status, code, message) {
    super(message);
    this.status = status;
    this.code = code;
  }
}

let pending = 0;
let onBusy = () => {};
export function setBusyListener(fn) { onBusy = fn; }

async function request(method, path, body) {
  pending++;
  onBusy(pending > 0);
  try {
    let res;
    try {
      res = await fetch(path, {
        method,
        credentials: 'same-origin',
        headers: body === undefined ? {} : { 'Content-Type': 'application/json' },
        body: body === undefined ? undefined : JSON.stringify(body),
      });
    } catch {
      throw new ApiError(0, 'NETWORK', "Can't reach the Pawdoku server. Check that it's running and try again.");
    }
    if (res.status === 204) return null;
    let data = null;
    try { data = await res.json(); } catch { /* non-JSON error body */ }
    if (!res.ok) {
      throw new ApiError(res.status, data?.code || 'ERROR', data?.message || `Request failed (${res.status}).`);
    }
    return data;
  } finally {
    pending--;
    onBusy(pending > 0);
  }
}

const game = (id, action) => `/api/games/${encodeURIComponent(id)}/${action}`;

export const api = {
  difficulties: () => request('GET', '/api/difficulties'),
  profile: () => request('GET', '/api/player/profile'),
  active: () => request('GET', '/api/games/active'),
  start: (difficulty) => request('POST', `/api/games/start?difficulty=${encodeURIComponent(difficulty)}`),
  state: (id) => request('GET', `/api/games/${encodeURIComponent(id)}`),
  placeCat: (id, row, col) => request('POST', game(id, 'place-cat'), { row, col }),
  undo: (id) => request('POST', game(id, 'undo')),
  pause: (id) => request('POST', game(id, 'pause')),
  resume: (id) => request('POST', game(id, 'resume')),
  abandon: (id) => request('POST', game(id, 'abandon')),
};
