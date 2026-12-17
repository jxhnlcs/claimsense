import { useCallback, useEffect, useState } from 'react'
import { api, type ClaimDetail, type ClaimEvent, type Decision } from '../api'
import { ErrorBox, RiskBadge, StatusBadge } from '../components'
import { date, describeContribution, money, statusLabel } from '../lib/format'

const RECOMMENDATION_TEXT: Record<string, string> = {
  AUTO_APPROVE: 'Risco baixo e abaixo do limite de aprovação automática. Pago sem revisão manual.',
  MANUAL_REVIEW: 'Precisa de um analista: risco médio, valor alto ou alguma regra da política violada.',
  SIU_REFERRAL: 'Sinais fortes de fraude ou pagamento indevido. Vai para a unidade de investigação (SIU).',
}

export default function ClaimDetailPage({ id }: { id: number }) {
  const [claim, setClaim] = useState<ClaimDetail | null>(null)
  const [events, setEvents] = useState<ClaimEvent[]>([])
  const [note, setNote] = useState('')
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<unknown>(null)

  const load = useCallback(() => {
    Promise.all([api.claim(id), api.events(id)])
      .then(([c, e]) => {
        setClaim(c)
        setEvents(e)
      })
      .catch(setError)
  }, [id])

  useEffect(load, [load])

  async function decide(decision: Decision) {
    setBusy(true)
    setError(null)
    try {
      await api.decide(id, decision, note)
      setNote('')
      load()
    } catch (e) {
      setError(e)
    } finally {
      setBusy(false)
    }
  }

  if (!claim) return <ErrorBox error={error} />

  const maxAbs = Math.max(0.5, ...claim.riskFactors.map((f) => Math.abs(f.contribution)))
  const canDecide = claim.allowedNext.length > 0

  return (
    <section>
      <a href="#/" className="back">← Fila de trabalho</a>
      <div className="page-head">
        <div>
          <h1 className="mono">{claim.claimNumber}</h1>
          <p className="muted">{claim.providerName} · {claim.procedureDescription}</p>
        </div>
        <div className="head-badges">
          <RiskBadge band={claim.riskBand} score={claim.riskScore} />
          <StatusBadge status={claim.status} />
        </div>
      </div>

      <ErrorBox error={error} />

      <div className="grid-2">
        <div className="card">
          <h2>Sinistro</h2>
          <dl className="facts">
            <dt>Beneficiário</dt><dd className="mono">{claim.memberId}</dd>
            <dt>NPI do prestador</dt><dd className="mono">{claim.providerNpi}</dd>
            <dt>Rede</dt><dd>{claim.inNetwork ? 'Na rede' : <strong className="warn">Fora da rede</strong>}</dd>
            <dt>Data do atendimento</dt><dd>{date(claim.serviceDate)} <span className="muted small">(enviado depois de {claim.daysToSubmit} dias)</span></dd>
            <dt>Procedimento (CPT)</dt><dd><span className="mono">{claim.procedureCode}</span> {claim.procedureDescription}</dd>
            <dt>Diagnóstico (CID-10)</dt><dd className="mono">{claim.diagnosisCode}</dd>
            <dt>Cobrado</dt>
            <dd>
              <span className="mono">{money(claim.billedAmount)}</span>
              {claim.typicalAmount != null && (
                <span className="muted small"> · típico {money(claim.typicalAmount)} ({(claim.billedAmount / claim.typicalAmount).toFixed(1)}×)</span>
              )}
            </dd>
            <dt>Autorização prévia</dt><dd className="mono">{claim.priorAuthNumber ?? '—'}</dd>
            <dt>Histórico</dt><dd className="small">Prestador: {claim.providerClaims30d} sinistros / 30 dias · Beneficiário: {claim.memberClaims90d} sinistros / 90 dias{claim.duplicateSuspected && <strong className="warn"> · possível duplicidade</strong>}</dd>
            <dt>Origem</dt><dd className="small">{claim.source}</dd>
          </dl>
        </div>

        <div className="card">
          <h2>Por que este score</h2>
          <p className="callout">{claim.recommendation && RECOMMENDATION_TEXT[claim.recommendation]}</p>
          <p className="muted small">
            Cada barra é a contribuição de uma feature em log-odds, comparada a um sinistro médio.
            Vermelho aumenta o risco, verde diminui. Modelo {claim.modelVersion}.
          </p>
          <ul className="factors">
            {claim.riskFactors.map((f) => (
              <li key={f.feature}>
                <div className="factor-label">
                  <span>{f.label}</span>
                  <span className="muted small">{describeContribution(f.contribution)}</span>
                </div>
                <div className="bar-track" aria-hidden>
                  <div className="bar-mid" />
                  <div
                    className={`bar ${f.contribution >= 0 ? 'up' : 'down'}`}
                    style={{
                      width: `${(Math.abs(f.contribution) / maxAbs) * 50}%`,
                      left: f.contribution >= 0 ? '50%' : `${50 - (Math.abs(f.contribution) / maxAbs) * 50}%`,
                    }}
                  />
                </div>
              </li>
            ))}
          </ul>
        </div>
      </div>

      <div className="grid-2">
        <div className="card">
          <h2>Decisão</h2>
          {canDecide ? (
            <>
              <label htmlFor="note">Nota do analista {claim.allowedNext.includes('DENIED') && <span className="muted small">(obrigatória para negar)</span>}</label>
              <textarea id="note" rows={3} value={note} onChange={(e) => setNote(e.target.value)}
                placeholder="Motivo da decisão. O motivo de uma negativa vai na notificação ao beneficiário." />
              <div className="actions">
                {claim.allowedNext.includes('APPROVED') && <button className="button primary" disabled={busy} onClick={() => decide('APPROVE')}>Aprovar</button>}
                {claim.allowedNext.includes('PENDING_INFO') && <button className="button" disabled={busy} onClick={() => decide('REQUEST_INFO')}>Pedir informação</button>}
                {claim.allowedNext.includes('DENIED') && <button className="button danger" disabled={busy || !note.trim()} onClick={() => decide('DENY')}>Negar</button>}
              </div>
            </>
          ) : (
            <p className="muted">Este sinistro está encerrado ({statusLabel[claim.status]}). Não cabem mais decisões.</p>
          )}
        </div>

        <div className="card">
          <h2>Histórico de auditoria</h2>
          <ol className="timeline">
            {events.map((e) => (
              <li key={e.id}>
                <span className="tl-type">{e.type}</span>
                <span className="small">
                  {e.toStatus && <>→ {statusLabel[e.toStatus]} · </>}{e.actor}
                </span>
                {e.note && <span className="muted small tl-note">{e.note}</span>}
                <time className="muted small">{new Date(e.occurredAt).toLocaleString('pt-BR')}</time>
              </li>
            ))}
          </ol>
        </div>
      </div>
    </section>
  )
}
