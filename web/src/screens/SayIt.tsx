import { useEffect, useRef, useState } from 'react'
import { spoken } from '../core/mysalio-core.mjs'
import { L, locale } from '../app/lang'
import { Muted } from '../app/ui'

/** A purchase as heard; anything not heard is null (core's Spoken.kt, the same rules as Android). */
export interface SpokenSpending {
  amount: number | null
  catId: string | null
  method: string | null
  date: string | null
  note: string | null
}

/** [categories] are the ones on offer, with the names the person sees. */
export const readSpoken = (said: string, categories: { id: string; name: string }[], today: string): SpokenSpending =>
  spoken(said, categories, today) as SpokenSpending

/** The browser's speech recognition. TypeScript has no types for it, so only what's used here. */
interface Recognition {
  lang: string
  maxAlternatives: number
  onresult: ((e: { results: ArrayLike<ArrayLike<{ transcript: string }>> }) => void) | null
  onerror: ((e: { error: string }) => void) | null
  onend: (() => void) | null
  start(): void
  stop(): void
  abort(): void
}

function recognition(): (new () => Recognition) | null {
  const w = window as unknown as Record<string, (new () => Recognition) | undefined>
  // The microphone needs https (or localhost); elsewhere the button would only fail
  return window.isSecureContext ? (w.SpeechRecognition ?? w.webkitSpeechRecognition ?? null) : null
}

function problem(error: string): string {
  switch (error) {
    case 'not-allowed':
    case 'service-not-allowed':
      return L("The microphone is blocked. Allow it for MySalio in the browser's site settings, or type it below.", 'Kipaza sauti kimezuiwa. Kiruhusu kwa MySalio kwenye mipangilio ya tovuti ya kivinjari, au andika hapa chini.')
    case 'audio-capture':
      return L('No microphone found. Type it below.', 'Hakuna kipaza sauti. Andika hapa chini.')
    case 'network':
      return L('Voice needs the internet on this browser. Type it below.', 'Sauti inahitaji mtandao kwenye kivinjari hiki. Andika hapa chini.')
    case 'language-not-supported':
      return L("This browser can't listen in this language. Type it below.", 'Kivinjari hiki hakielewi lugha hii kwa sauti. Andika hapa chini.')
    default:
      return L("Didn't catch that. Try again, or type it below.", 'Haikusikika. Jaribu tena, au andika hapa chini.')
  }
}

/**
 * "Chapati 150, M-Pesa": the browser listens and gives back words, and the shared core reads the purchase out of them.
 * Only fills in the form. Not shown in a browser without speech recognition (Firefox) or without https.
 */
export function SayIt({ categories, today, onHeard }: {
  categories: { id: string; name: string }[]
  today: string
  onHeard: (s: SpokenSpending) => void
}) {
  const [listening, setListening] = useState(false)
  const [message, setMessage] = useState<string | null>(null)
  const current = useRef<Recognition | null>(null)
  // Closing the sheet stops listening, and nothing heard after that counts
  useEffect(() => () => {
    const r = current.current
    current.current = null
    r?.abort()
  }, [])

  const Recognizer = recognition()
  if (!Recognizer) return null

  const heard = (guesses: string[]) => {
    // A few guesses, best first: take the first one with an amount in it
    const read = guesses.map((text) => ({ text, s: readSpoken(text, categories, today) }))
    const { text, s } = read.find((x) => x.s.amount != null) ?? read[0]
    const next =
      s.amount == null && s.catId == null ? L('No amount or category in that: add them below.', 'Hakuna kiasi wala kategoria: ziongeze hapa chini.')
      : s.amount == null ? L('No amount in that: type it below.', 'Hakuna kiasi: kiandike hapa chini.')
      : s.catId == null ? L('Pick a category below.', 'Chagua kategoria hapa chini.')
      : L('Check it, then tap Add.', 'Hakikisha, kisha gusa Rekodi.')
    setMessage(`${L(`Heard "${text}".`, `Imesikia "${text}".`)} ${next}`)
    onHeard(s)
  }

  const listen = () => {
    if (current.current) return current.current.stop()
    const r = new Recognizer()
    r.lang = locale().startsWith('sw') ? 'sw-KE' : 'en-KE'
    r.maxAlternatives = 5
    let answered = false
    const mine = () => current.current === r
    r.onresult = (e) => {
      const guesses = Array.from(e.results[0] ?? [], (g) => g.transcript.trim()).filter(Boolean)
      if (!mine() || guesses.length === 0) return
      answered = true
      heard(guesses)
    }
    r.onerror = (e) => {
      if (!mine()) return
      answered = true
      setMessage(problem(e.error))
    }
    r.onend = () => {
      if (!mine()) return
      current.current = null
      setListening(false)
      if (!answered) setMessage(problem('no-speech'))
    }
    current.current = r
    setMessage(null)
    try {
      r.start()
      setListening(true)
    } catch {
      current.current = null
      setMessage(problem('no-speech'))
    }
  }

  return (
    <div className="say-it">
      <button type="button" className={`btn ghost wide ${listening ? 'on' : ''}`} onClick={listen}>
        <svg viewBox="0 0 24 24" width="22" height="22" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
          <path d="M12 15a3 3 0 0 0 3-3V6a3 3 0 0 0-6 0v6a3 3 0 0 0 3 3zM6 11v1a6 6 0 0 0 12 0v-1M12 18v3M9 21h6" />
        </svg>
        {listening ? L('Listening… tap to stop', 'Inasikiliza… gusa kusimamisha') : L('Say it', 'Sema')}
      </button>
      <div role="status">{message && <Muted>{message}</Muted>}</div>
      {!message && (
        <Muted>
          {L(
            'e.g. "Chapati 150, M-Pesa". Your browser turns speech into words, and may use the internet to do it. MySalio keeps no recording.',
            'mf. "Chapati mia na hamsini, M-Pesa". Kivinjari chako hugeuza sauti kuwa maneno, na huenda kikatumia mtandao. MySalio haihifadhi sauti.',
          )}
        </Muted>
      )}
    </div>
  )
}
