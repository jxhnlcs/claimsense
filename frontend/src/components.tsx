import type { ClaimStatus, Confidence, RiskBand } from './api'
import { pct, statusLabel } from './lib/format'

export function RiskBadge({ band, score }: { band: RiskBand | null; score: number | null }) {
  if (!band || score == null) return <span className="muted">—</span>
  return (
    <span className={`badge risk-${band.toLowerCase()}`} title={`Probabilidade do modelo ${pct(score, 1)}`}>
      {band} · {pct(score)}
    </span>
  )
}

export function StatusBadge({ status }: { status: ClaimStatus }) {
  return <span className={`badge status-${status.toLowerCase()}`}>{statusLabel[status]}</span>
}

export function ConfidenceBadge({ confidence }: { confidence: Confidence }) {
  return <span className={`badge conf-${confidence.toLowerCase()}`}>{confidence}</span>
}

export function ErrorBox({ error }: { error: unknown }) {
  if (!error) return null
  const msg = error instanceof Error ? error.message : String(error)
  return (
    <div className="error" role="alert">
      {msg}. A API está rodando na porta 8080?
    </div>
  )
}
