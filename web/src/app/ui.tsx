/* Small building blocks every screen uses. */
import { useEffect, useId, useRef, useState, type ReactNode } from 'react'
import { L } from './lang'

export function Card({ children, className = '' }: { children: ReactNode; className?: string }) {
  return <section className={`card ${className}`}>{children}</section>
}

/** [actionLabel]: what the action button says to a screen reader, when "+ Add" alone wouldn't say what it adds. */
export function SectionTitle({ children, action, onAction, actionLabel }: { children: ReactNode; action?: string; onAction?: () => void; actionLabel?: string }) {
  return (
    <div className="section-title">
      <h2>{children}</h2>
      {action && (
        <button type="button" className="link" onClick={onAction} aria-label={actionLabel}>
          + {action}
        </button>
      )}
    </div>
  )
}

export function Row({ label, value, strong, onClick }: { label: ReactNode; value: ReactNode; strong?: boolean; onClick?: () => void }) {
  const content = (
    <>
      <span className="row-label">{label}</span>
      <span className="row-value">{value}</span>
    </>
  )
  return onClick ? (
    <button type="button" className={`row tappable ${strong ? 'strong' : ''}`} onClick={onClick}>
      {content}
    </button>
  ) : (
    <div className={`row ${strong ? 'strong' : ''}`}>{content}</div>
  )
}

/** A class that makes a number swell once each time [value] changes (not when first shown). */
export function useBump(value: unknown): string {
  const prev = useRef(value)
  const [n, setN] = useState(0)
  useEffect(() => {
    if (prev.current === value) return
    prev.current = value
    setN((x) => x + 1)
  }, [value])
  return n ? `bump${n % 2}` : ''
}

export const Muted =({ children }: { children: ReactNode }) => <p className="muted">{children}</p>

/** [label]: what the bar measures, for screen readers. The value they hear is the real share, over 100% too. */
export function Bar({ pct, tone, label }: { pct: number; tone: 'ok' | 'amber' | 'over' | 'light'; label?: string }) {
  const p = Math.max(0, Math.min(100, pct))
  const real = Math.max(0, Math.round(pct))
  return (
    <div className={`bar ${tone}`} role="progressbar" aria-label={label} aria-valuemin={0} aria-valuemax={100} aria-valuenow={Math.round(p)}
      aria-valuetext={L(`${real}% used`, `${real}% imetumika`)}>
      <div style={{ width: `${p}%` }} />
    </div>
  )
}

/** [selected] undefined: a one-tap action, not a choice that stays on. */
export function Chip({ selected, onClick, children }: { selected?: boolean; onClick: () => void; children: ReactNode }) {
  return (
    <button type="button" className={`chip ${selected ? 'on' : ''}`} aria-pressed={selected} onClick={onClick}>
      {children}
    </button>
  )
}

/** A shillings field: digits only, shown with a KES prefix and the number keypad on phones. */
export function KesField({ label, value, onChange, autoFocus, big }: {
  label: string
  value: string
  onChange: (v: string) => void
  autoFocus?: boolean
  big?: boolean
}) {
  const id = useId()
  return (
    <div className="field">
      <label htmlFor={id}>{label}</label>
      <div className={`kes-input ${big ? 'big' : ''}`}>
        <span>KES</span>
        <input
          id={id}
          inputMode="numeric"
          autoComplete="off"
          autoFocus={autoFocus}
          value={value ? Number(value).toLocaleString('en-US') : ''}
          onChange={(e) => onChange(e.target.value.split('.')[0].replace(/\D/g, '').slice(0, 9))}
        />
      </div>
    </div>
  )
}

/** [error]: true marks the field; a message also shows under it, in place of the hint. */
export function TextField({ label, value, onChange, hint, error, inputMode, maxLength = 80, autoFocus, autoComplete = 'off', type = 'text' }: {
  label: string
  value: string
  onChange: (v: string) => void
  hint?: string
  error?: boolean | string | null
  inputMode?: 'text' | 'numeric' | 'tel'
  maxLength?: number
  autoFocus?: boolean
  autoComplete?: string
  type?: 'text' | 'password'
}) {
  const id = useId()
  const note = typeof error === 'string' && error ? error : hint
  // Usernames, passwords and codes: no capital first letter or spelling fixes from the phone's keyboard
  const literal = type === 'password' || autoComplete === 'username' || autoComplete === 'one-time-code'
  return (
    <div className={`field ${error ? 'error' : ''}`}>
      <label htmlFor={id}>{label}</label>
      <input id={id} type={type} value={value} inputMode={inputMode} maxLength={maxLength} autoFocus={autoFocus} autoComplete={autoComplete}
        autoCapitalize={literal ? 'none' : undefined} autoCorrect={literal ? 'off' : undefined} spellCheck={literal ? false : undefined}
        aria-invalid={error ? true : undefined} aria-describedby={note ? `${id}-note` : undefined} onChange={(e) => onChange(e.target.value)} />
      {note && <small id={`${id}-note`}>{note}</small>}
    </div>
  )
}

/**
 * A bottom sheet on phones, a centred dialog on wide screens. Escape or a tap outside closes it, unless [locked]:
 * then it has no ✕ either, and only its own buttons close it.
 */
export function Sheet({ title, onClose: close, children, locked }: { title: string; onClose: () => void; children: ReactNode; locked?: boolean }) {
  const ref = useRef<HTMLDialogElement>(null)
  // Slides down before it goes (✕, Escape or a tap outside); at once when less motion is asked for
  const onClose = () => {
    const d = ref.current
    if (!d || d.classList.contains('closing') || matchMedia('(prefers-reduced-motion: reduce)').matches) return close()
    d.classList.add('closing')
    setTimeout(close, 230)
  }
  useEffect(() => {
    const d = ref.current
    if (!d || d.open) return
    // Where focus was, so it goes back there (not to the top of the page) when the sheet goes
    const opener = document.activeElement instanceof HTMLElement ? document.activeElement : null
    d.showModal()
    // showModal focuses the first button (✕); start in the first field instead, so typing goes straight in
    d.querySelector<HTMLElement>('input:not([type="checkbox"])')?.focus()
    return () => {
      if (d.open) d.close()
      if (opener?.isConnected) opener.focus({ preventScroll: true })
    }
  }, [])
  return (
    <dialog
      ref={ref}
      className="sheet"
      aria-label={title}
      onCancel={(e) => {
        e.preventDefault()
        if (!locked) onClose()
      }}
      onClick={(e) => {
        if (!locked && e.target === ref.current) onClose()
      }}      // Some browsers close a dialog on a second Escape even when told not to: a locked one opens again
      onClose={() => {
        if (locked && ref.current && !ref.current.open) ref.current.showModal()
      }}

    >
      <div className="sheet-body">
        <div className="sheet-head">
          <h2>{title}</h2>
          {!locked && (
            <button type="button" className="icon" aria-label={L('Close', 'Funga')} onClick={onClose}>
              ✕
            </button>
          )}
        </div>
        {children}
      </div>
    </dialog>
  )
}

/** A form in a sheet with Save and Cancel. */
export function FormSheet({ title, canSave, onSave, onClose, children, saveLabel }: {
  title: string
  canSave: boolean
  onSave: () => void
  onClose: () => void
  children: ReactNode
  saveLabel?: string
}) {
  return (
    <Sheet title={title} onClose={onClose}>
      <form
        className="form"
        onSubmit={(e) => {
          e.preventDefault()
          if (!canSave) return
          onSave()
          onClose()
        }}
      >
        {children}
        <div className="actions">
          <button type="button" className="btn ghost" onClick={onClose}>
            {L('Cancel', 'Ghairi')}
          </button>
          <button type="submit" className="btn" disabled={!canSave}>
            {saveLabel ?? L('Save', 'Hifadhi')}
          </button>
        </div>
      </form>
    </Sheet>
  )
}

export function Confirm({ title, text, confirm, danger, onConfirm, onClose }: {
  title: string
  text: string
  confirm: string
  danger?: boolean
  onConfirm: () => void
  onClose: () => void
}) {
  return (
    <Sheet title={title} onClose={onClose}>
      <p>{text}</p>
      <div className="actions">
        <button type="button" className="btn ghost" onClick={onClose}>
          {L('Cancel', 'Ghairi')}
        </button>
        <button
          type="button"
          className={`btn ${danger ? 'danger' : ''}`}
          onClick={() => {
            onConfirm()
            onClose()
          }}
        >
          {confirm}
        </button>
      </div>
    </Sheet>
  )
}
