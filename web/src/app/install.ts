// Home-screen install. iPhones never offer to install a web app, so MySalio shows how (Account → "Put MySalio on your
// iPhone") until it's opened from the home screen.

/** An iPhone or iPad (iPads report themselves as a Mac, with touch). */
export function isIOS(nav: Pick<Navigator, 'userAgent' | 'platform' | 'maxTouchPoints'> = navigator): boolean {
  return /iPhone|iPad|iPod/.test(nav.userAgent) || (nav.platform === 'MacIntel' && nav.maxTouchPoints > 1)
}

/** Opened from the home screen, not in a browser tab. */
export function isInstalled(): boolean {
  return window.matchMedia?.('(display-mode: standalone)').matches === true || (navigator as { standalone?: boolean }).standalone === true
}

/** Show the iPhone steps: on an iPhone, in a browser tab. */
export const showIPhoneSteps = (): boolean => isIOS() && !isInstalled()

/**
 * The worker that keeps the app's files for offline use (public/sw.js). Only in the built app: in development the
 * files change on every save.
 */
export function registerWorker(prod: boolean): void {
  if (!prod || !('serviceWorker' in navigator)) return
  window.addEventListener('load', () => void navigator.serviceWorker.register('/sw.js').catch(() => null))
}
