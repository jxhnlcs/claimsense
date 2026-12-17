import { useEffect, useState } from 'react'
import { api, type ExtractionResult, type SampleDocument } from '../api'
import { ConfidenceBadge, ErrorBox } from '../components'

const FIELD_LABELS: Record<string, string> = {
  memberId: 'ID do beneficiário',
  providerName: 'Nome do prestador',
  providerNpi: 'NPI do prestador',
  serviceDate: 'Data do atendimento (AAAA-MM-DD)',
  procedureCode: 'Código CPT',
  diagnosisCode: 'Código CID-10',
  billedAmount: 'Valor cobrado (USD)',
  networkStatus: 'Rede (in-network / out-of-network)',
  priorAuthNumber: 'Nº da autorização prévia',
}

export default function NewFromDocumentPage() {
  const [samples, setSamples] = useState<SampleDocument[]>([])
  const [text, setText] = useState('')
  const [result, setResult] = useState<ExtractionResult | null>(null)
  const [values, setValues] = useState<Record<string, string>>({})
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState<unknown>(null)
  const [showRedacted, setShowRedacted] = useState(false)

  useEffect(() => {
    api.samples().then(setSamples).catch(setError)
  }, [])

  async function extract() {
    setBusy(true)
    setError(null)
    setResult(null)
    try {
      const r = await api.extract(text)
      setResult(r)
      setValues(Object.fromEntries(Object.entries(r.fields).map(([k, f]) => [k, f.value])))
    } catch (e) {
      setError(e)
    } finally {
      setBusy(false)
    }
  }

  async function submit() {
    setBusy(true)
    setError(null)
    try {
      const claim = await api.submit({
        memberId: values.memberId,
        providerNpi: values.providerNpi,
        providerName: values.providerName,
        serviceDate: values.serviceDate,
        procedureCode: values.procedureCode,
        diagnosisCode: values.diagnosisCode,
        billedAmount: Number(values.billedAmount),
        inNetwork: values.networkStatus === 'in-network',
        priorAuthNumber: values.priorAuthNumber || null,
      })
      window.location.hash = `#/claims/${claim.id}`
    } catch (e) {
      setError(e)
    } finally {
      setBusy(false)
    }
  }

  return (
    <section>
      <div className="page-head">
        <div>
          <h1>Entrada por documento</h1>
          <p className="muted">
            Cole um documento de sinistro. Os dados pessoais (PHI) são removidos antes de o texto chegar ao modelo, e
            cada campo extraído é conferido com o documento antes de aparecer para você.
          </p>
        </div>
      </div>

      <ErrorBox error={error} />

      <div className="grid-2">
        <div className="card">
          <h2>1 · Documento</h2>
          <label htmlFor="sample">Carregar um exemplo</label>
          <select id="sample" defaultValue="" onChange={(e) => {
            const s = samples.find((x) => x.id === e.target.value)
            if (s) { setText(s.text); setResult(null) }
          }}>
            <option value="" disabled>Escolha um documento de exemplo…</option>
            {samples.map((s) => <option key={s.id} value={s.id}>{s.title}</option>)}
          </select>
          <label htmlFor="doc">Texto do documento</label>
          <textarea id="doc" className="mono doc" rows={18} value={text} onChange={(e) => setText(e.target.value)}
            placeholder="Formulário CMS-1500, conta detalhada, carta do prestador…" />
          <div className="actions">
            <button className="button primary" disabled={busy || !text.trim()} onClick={extract}>
              {busy && !result ? 'Extraindo…' : 'Extrair campos'}
            </button>
          </div>
        </div>

        <div className="card">
          <h2>2 · Revisar a extração</h2>
          {!result && <p className="muted">Os campos extraídos aparecem aqui, cada um com sua evidência e um nível de confiança.</p>}
          {result && (
            <>
              <div className="meta-row small">
                <span>Extrator: <strong className="mono">{result.extractor}</strong></span>
                <span>Itens de PHI removidos: <strong>{result.phiRedactions}</strong></span>
                <button className="link" onClick={() => setShowRedacted((v) => !v)}>
                  {showRedacted ? 'Esconder' : 'Mostrar'} o que o modelo viu
                </button>
              </div>
              {result.fallbackUsed && (
                <div className="warn-box">O extrator principal falhou ({result.fallbackReason}). Foi usado o fallback por regex.</div>
              )}
              {result.needsHumanReview && (
                <div className="warn-box">Alguns campos obrigatórios têm confiança baixa. Confira com o documento antes de enviar.</div>
              )}
              {showRedacted && <pre className="redacted">{result.redactedText}</pre>}
              <div className="fields">
                {Object.entries(result.fields).map(([key, f]) => (
                  <div key={key} className={`field conf-row-${f.confidence.toLowerCase()}`}>
                    <div className="field-head">
                      <label htmlFor={`f-${key}`}>{FIELD_LABELS[key] ?? key}</label>
                      <ConfidenceBadge confidence={f.confidence} />
                    </div>
                    <input id={`f-${key}`} className="mono" value={values[key] ?? ''}
                      onChange={(e) => setValues((v) => ({ ...v, [key]: e.target.value }))} />
                    {f.evidence && <div className="evidence small">“{f.evidence}”</div>}
                    {f.issues.map((i) => <div key={i} className="issue small">{i}</div>)}
                  </div>
                ))}
              </div>
              <div className="actions">
                <button className="button primary" disabled={busy} onClick={submit}>Enviar sinistro para pontuação</button>
              </div>
            </>
          )}
        </div>
      </div>
    </section>
  )
}
