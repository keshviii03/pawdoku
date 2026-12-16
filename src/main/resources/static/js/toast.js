import { h } from './dom.js';

export function toast(message, kind = 'info', ms = 2600) {
  const root = document.getElementById('toasts');
  const el = h('div', { class: `toast ${kind}` }, message);
  root.append(el);
  while (root.children.length > 3) root.firstChild.remove();
  setTimeout(() => {
    el.classList.add('leaving');
    setTimeout(() => el.remove(), 250);
  }, ms);
}
