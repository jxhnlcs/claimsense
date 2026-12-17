import { useEffect, useState } from 'react'
import ClaimDetailPage from './pages/ClaimDetailPage'
import ModelPage from './pages/ModelPage'
import NewFromDocumentPage from './pages/NewFromDocumentPage'
import QueuePage from './pages/QueuePage'

function useHashRoute() {
  const [hash, setHash] = useState(() => window.location.hash || '#/')
  useEffect(() => {
    const onChange = () => setHash(window.location.hash || '#/')
    window.addEventListener('hashchange', onChange)
    return () => window.removeEventListener('hashchange', onChange)
  }, [])
  return hash.slice(1)
}

const NAV = [
  { href: '#/', label: 'Fila de trabalho', match: (r: string) => r === '/' || r.startsWith('/claims') },
  { href: '#/intake', label: 'Entrada por documento', match: (r: string) => r === '/intake' },
  { href: '#/model', label: 'Modelo e avaliações', match: (r: string) => r === '/model' },
]

export default function App() {
  const route = useHashRoute()
  const claimMatch = route.match(/^\/claims\/(\d+)$/)

  let page
  if (claimMatch) page = <ClaimDetailPage id={Number(claimMatch[1])} />
  else if (route === '/intake') page = <NewFromDocumentPage />
  else if (route === '/model') page = <ModelPage />
  else page = <QueuePage />

  return (
    <div className="shell">
      <header className="topbar">
        <a className="brand" href="#/">
          <span className="brand-mark" aria-hidden>CS</span>
          ClaimSense
        </a>
        <nav aria-label="Principal">
          {NAV.map((n) => (
            <a key={n.href} href={n.href} aria-current={n.match(route) ? 'page' : undefined}>
              {n.label}
            </a>
          ))}
        </nav>
        <span className="env">Dados sintéticos · demo</span>
      </header>
      <main className="content">{page}</main>
    </div>
  )
}
