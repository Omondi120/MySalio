import { isSw } from './lang'

/** The privacy policy and terms people accept at sign-up: the "Version" in public/legal/*.html. Change them together. */
export const TERMS_VERSION = '2026-12-19'

/** Other people's software and fonts: one page for both languages, because the licences themselves are in English. */
export const LICENCES_URL = '/legal/licences.html'

export const legalUrl = (page: 'privacy' | 'terms'): string => `/legal/${page}${isSw() ? '-sw' : ''}.html`
