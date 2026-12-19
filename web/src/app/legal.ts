import { isSw } from './lang'

/** The privacy policy and terms people accept at sign-up: the "Version" in public/legal/*.html. Change them together. */
export const TERMS_VERSION = '2026-12-19'

export const legalUrl = (page: 'privacy' | 'terms'): string => `/legal/${page}${isSw() ? '-sw' : ''}.html`
