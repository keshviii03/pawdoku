// All illustrations are drawn in code so the app ships without image assets.
const INK = '#3B2A4A';
export const FURS = ['#FFE2B8', '#FFB27A', '#D9CCF5', '#FFFFFF', '#FFC6D9', '#C9D3E6', '#F2D6A2'];

export function catSvg(fur = FURS[0], { sad = false } = {}) {
  const eyes = sad
    ? `<path d="M19 37 q4 -4 8 0" stroke="${INK}" stroke-width="3" fill="none" stroke-linecap="round"/>
       <path d="M37 37 q4 -4 8 0" stroke="${INK}" stroke-width="3" fill="none" stroke-linecap="round"/>
       <path d="M46 42 q2 4 0 7" stroke="#7CC3F2" stroke-width="3" fill="none" stroke-linecap="round"/>`
    : `<ellipse cx="23" cy="37" rx="3.4" ry="4.4" fill="${INK}"/><circle cx="24.2" cy="35.4" r="1.2" fill="#fff"/>
       <ellipse cx="41" cy="37" rx="3.4" ry="4.4" fill="${INK}"/><circle cx="42.2" cy="35.4" r="1.2" fill="#fff"/>`;
  const mouth = sad
    ? `<path d="M32 46 v1.5 M32 47.5 q-3 -2.5 -6 0 M32 47.5 q3 -2.5 6 0" stroke="${INK}" stroke-width="2" fill="none" stroke-linecap="round"/>`
    : `<path d="M32 46 v2 M32 48 q-3 3 -6 1 M32 48 q3 3 6 1" stroke="${INK}" stroke-width="2" fill="none" stroke-linecap="round"/>`;
  return `<svg class="cat" viewBox="0 0 64 64" aria-hidden="true" focusable="false">
    <path d="M9 31 L11 7 L26 18 Z" fill="${fur}" stroke="${INK}" stroke-width="3" stroke-linejoin="round"/>
    <path d="M55 31 L53 7 L38 18 Z" fill="${fur}" stroke="${INK}" stroke-width="3" stroke-linejoin="round"/>
    <path d="M13 22 L14 14 L20 18 Z" fill="#FFB3C7"/><path d="M51 22 L50 14 L44 18 Z" fill="#FFB3C7"/>
    <ellipse cx="32" cy="39" rx="23" ry="19" fill="${fur}" stroke="${INK}" stroke-width="3"/>
    ${eyes}
    <path d="M29 42 h6 l-3 3.4 z" fill="#FF7FA6"/>
    ${mouth}
    <circle cx="15.5" cy="44" r="3.2" fill="#FF9EBB" opacity=".55"/><circle cx="48.5" cy="44" r="3.2" fill="#FF9EBB" opacity=".55"/>
    <path d="M6 41 l8 1.5 M6 47 l8 -1 M58 41 l-8 1.5 M58 47 l-8 -1" stroke="${INK}" stroke-width="1.6" stroke-linecap="round" opacity=".55"/>
  </svg>`;
}

export function heartSvg(full = true) {
  return `<svg class="heart ${full ? 'full' : 'empty'}" viewBox="0 0 32 32" aria-hidden="true">
    <path d="M16 28 C5 20 3 12 8 8 C12 5 15 8 16 11 C17 8 20 5 24 8 C29 12 27 20 16 28 Z"
      fill="${full ? '#FF6F9B' : '#E9E1F0'}" stroke="${INK}" stroke-width="2.4" stroke-linejoin="round"/>
    ${full ? '<path d="M10 11 q2 -2 4 0" stroke="#fff" stroke-width="2" fill="none" stroke-linecap="round" opacity=".8"/>' : ''}
  </svg>`;
}

export function pawSvg(color = '#FF9EC0') {
  return `<svg class="paw" viewBox="0 0 32 32" aria-hidden="true">
    <g fill="${color}" stroke="${INK}" stroke-width="2" stroke-linejoin="round">
      <ellipse cx="7" cy="14" rx="3" ry="4" transform="rotate(-20 7 14)"/>
      <ellipse cx="13" cy="8" rx="3" ry="4.2" transform="rotate(-6 13 8)"/>
      <ellipse cx="20" cy="8" rx="3" ry="4.2" transform="rotate(6 20 8)"/>
      <ellipse cx="26" cy="14" rx="3" ry="4" transform="rotate(20 26 14)"/>
      <path d="M16 15 C11 15 7 21 9 25 C10.5 28 14 27 16 27 C18 27 21.5 28 23 25 C25 21 21 15 16 15 Z"/>
    </g></svg>`;
}

export function starSvg(on = true) {
  return `<svg class="star ${on ? 'on' : 'off'}" viewBox="0 0 32 32" aria-hidden="true">
    <path d="M16 3 L20 12 L29.5 13 L22.5 19.5 L24.5 29 L16 24 L7.5 29 L9.5 19.5 L2.5 13 L12 12 Z"
      fill="${on ? '#FFC93C' : '#EFE8F5'}" stroke="${INK}" stroke-width="2.4" stroke-linejoin="round"/></svg>`;
}

export function medalSvg(tier) {
  const fill = { gold: '#FFC93C', silver: '#C9D1DE', bronze: '#D99A6C' }[tier];
  return `<svg class="medal-icon" viewBox="0 0 32 32" aria-hidden="true">
    <path d="M9 3 h6 l2 9 h-6 z M23 3 h-6 l-2 9 h6 z" fill="#FF9EC0" stroke="${INK}" stroke-width="2" stroke-linejoin="round"/>
    <circle cx="16" cy="20" r="9" fill="${fill}" stroke="${INK}" stroke-width="2.4"/>
    <path d="M16 14.5 l1.7 3.5 3.8.4 -2.8 2.6 .8 3.8 -3.5 -1.9 -3.5 1.9 .8 -3.8 -2.8 -2.6 3.8 -.4 z" fill="#fff" opacity=".8"/>
  </svg>`;
}

export function crossSvg() {
  return `<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M6 6 L18 18 M18 6 L6 18" stroke="currentColor" stroke-width="3.2" stroke-linecap="round"/></svg>`;
}
