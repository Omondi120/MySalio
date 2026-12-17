import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { App } from './app/App'
import { registerWorker } from './app/install'
import './styles.css'

// Keeps the app's own files so it opens offline from the home screen
registerWorker(import.meta.env.PROD)

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <App />
  </StrictMode>,
)

// The splash fades once the first screen is drawn (after its mark has grown in), then leaves the page
const splash = document.getElementById('splash')
if (splash) {
  setTimeout(() => {
    splash.classList.add('out')
    setTimeout(() => splash.remove(), 400)
  }, 650)
}
