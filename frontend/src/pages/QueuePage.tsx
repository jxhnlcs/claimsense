import { useEffect, useMemo, useState } from 'react'
import { api, type ClaimStatus, type ClaimSummary } from '../api'
import { ErrorBox, RiskBadge, StatusBadge } from '../components'
import { date, money, statusLabel } from '../lib/format'

const FILTERS: (ClaimStatus | 'ALL')[] = ['ALL', 'SIU_REFERRAL', 'IN_REVIEW', 'PENDING_INFO', 'AUTO_APPROVED', 'APPROVED', 'DENIED']

export default function QueuePage() {
  const [claims, setClaims] = useState<ClaimSummary[] | null>(null)
  const [filter, setFilter] = useState<ClaimStatus | 'ALL'>('ALL')
  const [error, setError] = useState<unknown>(null)

  useEffect(() => {
    api.queue().then(setClaims).catch(setError)
  }, [])

  const counts = useMemo(() => {
    const c: Partial<Record<ClaimStatus, number>> = {}
    claims?.forEach((x) => (c[x.status] = (c[x.status] ?? 0) + 1))
    return c
  }, [claims])

  const shown = claims?.filter((c) => filter === 'ALL' || c.status === filter) ?? []
  const needsHuman = (counts.IN_REVIEW ?? 0) + (counts.SIU_REFERRAL ?? 0) + (counts.PENDING_INFO ?? 0)
  const autoRate = claims?.length ? (counts.AUTO_APPROVED ?? 0) / claims.length : 0

  return (
    <section>
      <div className="page-head">
        <div>
          <h1>Fila de trabalho</h1>
          <p className="muted">Sinistros ordenados pelo score de risco do modelo. Maior risco primeiro.</p>
        </div>
        <a className="button primary" href="#/intake">Novo sinistro a partir de documento</a>
      </div>

      <ErrorBox error={error} />

      {claims && (
        <div className="stats">
          <div className="stat"><span>{claims.length}</span>sinistros</div>
          <div className="stat"><span>{needsHuman}</span>precisam de analista</div>
          <div className="stat"><span>{counts.SIU_REFERRAL ?? 0}</span>enviados ao SIU</div>
          <div className="stat"><span>{Math.round(autoRate * 100)}%</span>aprovados automaticamente</div>
        </div>
      )}

      <div className="chips" role="group" aria-label="Filtrar por status">
        {FILTERS.map((f) => (
          <button key={f} className="chip" aria-pressed={filter === f} onClick={() => setFilter(f)}>
            {f === 'ALL' ? 'Todos' : statusLabel[f]}
            {f !== 'ALL' && counts[f] ? <span className="chip-count">{counts[f]}</span> : null}
          </button>
        ))}
      </div>

      <div className="table-wrap">
        <table>
          <thead>
            <tr>
              <th>Sinistro</th>
              <th>Prestador</th>
              <th>Procedimento</th>
              <th>Data do atendimento</th>
              <th className="num">Cobrado</th>
              <th>Risco</th>
              <th>Fator principal</th>
              <th>Status</th>
            </tr>
          </thead>
          <tbody>
            {shown.map((c) => (
              <tr key={c.id} onClick={() => (window.location.hash = `#/claims/${c.id}`)} className="clickable">
                <td><a href={`#/claims/${c.id}`} className="mono">{c.claimNumber}</a></td>
                <td>{c.providerName}</td>
                <td><span className="mono">{c.procedureCode}</span> <span className="muted small">{c.procedureDescription}</span></td>
                <td>{date(c.serviceDate)}</td>
                <td className="num mono">{money(c.billedAmount)}</td>
                <td><RiskBadge band={c.riskBand} score={c.riskScore} /></td>
                <td className="small">{c.topFactor}</td>
                <td><StatusBadge status={c.status} /></td>
              </tr>
            ))}
            {claims && shown.length === 0 && (
              <tr><td colSpan={8} className="empty">Nenhum sinistro com este status.</td></tr>
            )}
          </tbody>
        </table>
      </div>
    </section>
  )
}
