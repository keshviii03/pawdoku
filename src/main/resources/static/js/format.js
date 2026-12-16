export function fmtTime(ms) {
  const total = Math.max(0, Math.floor(ms / 1000));
  return `${Math.floor(total / 60)}:${String(total % 60).padStart(2, '0')}`;
}

export function fmtSeconds(seconds) {
  return fmtTime(seconds * 1000);
}

export function plural(n, one, many) {
  return n === 1 ? one : (many || one + 's');
}
