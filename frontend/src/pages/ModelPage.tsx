import { useEffect, useState } from 'react'
import { api, type EvalReport, type ModelReport, type ThresholdMetrics } from '../api'
import { ErrorBox } from '../components'
import { pct } from '../lib/format'

function Confusion({ m }: { m: ThresholdMetrics }) {
  return (
    <table className="confusion" aria-label={`Matriz de confusão no threshold ${m.threshold}`}>
      <thead>
        <tr><th></th><th>Sinalizado</th><th>Não sinalizado</th></tr>
      </thead>
      <tbody>
        <tr><th>Precisa de revisão</th><td className="good">{m.truePositives}<span>TP</span></td><td className="bad">{m.falseNegatives}<span>FN</span></td></tr>
        <tr><th>Limpo</th><td className="bad">{m.falsePositives}<span>FP</span></td><td className="good">{m.trueNegatives}<span>TN</span></td></tr>
      </tbody>
    </table>
  )
}

export default function ModelPage() {
  const [model, setModel] = useState<ModelReport | null>(null)
  const [evalReport, setEvalReport] = useState<EvalReport | null>(null)
  const [running, setRunning] = useState(false)
  const [error, setError] = useState<unknown>(null)

  useEffect(() => {
    api.model().then(setModel).catch(setError)
  }, [])

  async function runEval() {
    setRunning(true)
    setError(null)
    try {
      setEvalReport(await api.evalExtraction())
    } catch (e) {
      setError(e)
    } finally {
      setRunning(false)
    }
  }

  const maxW = model ? Math.max(...model.weights.map((w) => Math.abs(w.weight))) : 1

  return (
    <section>
      <div className="page-head">
        <div>
          <h1>Modelo e avaliações</h1>
          <p className="muted">Quão boa é a IA, medida em dados que ela não viu no treino.</p>
        </div>
      </div>
      <ErrorBox error={error} />

      {model && (
        <>
          <div className="stats">
            <div className="stat"><span>{model.model.rocAuc.toFixed(3)}</span>ROC AUC (modelo)</div>
            <div className="stat"><span>{model.naiveRuleBaseline.rocAuc.toFixed(3)}</span>ROC AUC (regra: cobrado ≥ 2× o típico)</div>
            <div className="stat"><span>{pct(model.model.positiveRate, 1)}</span>taxa base (precisa de revisão)</div>
            <div className="stat"><span>{model.model.brierScore.toFixed(3)}</span>Brier score (calibração)</div>
          </div>

          <div className="card">
            <h2>Thresholds: a escolha de negócio</h2>
            <p className="muted small">
              Treinado em {model.trainSize.toLocaleString('pt-BR')} sinistros sintéticos, testado em {model.model.testSize.toLocaleString('pt-BR')} separados antes do treino ({model.version}).
              Um threshold menor pega mais sinistros problemáticos (recall), mas manda mais sinistros limpos para os analistas (precisão).
            </p>
            <div className="threshold-grid">
              {model.model.thresholds.map((t) => (
                <div key={t.threshold} className="threshold">
                  <h3>Score ≥ {t.threshold}</h3>
                  <dl className="facts compact">
                    <dt>Precisão</dt><dd>{pct(t.precision, 1)}</dd>
                    <dt>Recall</dt><dd>{pct(t.recall, 1)}</dd>
                    <dt>F1</dt><dd>{t.f1.toFixed(3)}</dd>
                    <dt>Sinalizados</dt><dd>{pct(t.flaggedRate, 1)} dos sinistros</dd>
                  </dl>
                  <Confusion m={t} />
                </div>
              ))}
            </div>
          </div>

          <div className="card">
            <h2>Pesos aprendidos (features padronizadas)</h2>
            <ul className="factors">
              {[...model.weights].sort((a, b) => Math.abs(b.weight) - Math.abs(a.weight)).map((w) => (
                <li key={w.feature}>
                  <div className="factor-label"><span>{w.label}</span><span className="mono small">{w.weight.toFixed(3)}</span></div>
                  <div className="bar-track" aria-hidden>
                    <div className="bar-mid" />
                    <div className={`bar ${w.weight >= 0 ? 'up' : 'down'}`} style={{
                      width: `${(Math.abs(w.weight) / maxW) * 50}%`,
                      left: w.weight >= 0 ? '50%' : `${50 - (Math.abs(w.weight) / maxW) * 50}%`,
                    }} />
                  </div>
                </li>
              ))}
            </ul>
          </div>
        </>
      )}

      <div className="card">
        <div className="card-head">
          <h2>Extração de documentos: avaliação no golden set</h2>
          <button className="button primary" disabled={running} onClick={runEval}>{running ? 'Rodando…' : 'Rodar avaliação'}</button>
        </div>
        <p className="muted small">
          Roda o extrator ativo nos documentos de exemplo rotulados à mão e compara cada campo com o gabarito.
          Rode antes e depois de qualquer mudança de prompt ou de modelo.
        </p>
        {evalReport && (
          <>
            <div className="stats">
              <div className="stat"><span className="mono small-num">{evalReport.extractor}</span>extrator</div>
              <div className="stat"><span>{pct(evalReport.fieldAccuracy, 1)}</span>acurácia por campo</div>
              <div className="stat"><span>{pct(evalReport.documentExactMatch)}</span>documentos 100% corretos</div>
            </div>
            <div className="table-wrap">
              <table>
                <thead><tr><th>Documento</th><th className="num">Corretos</th><th>Divergências (esperado → obtido)</th></tr></thead>
                <tbody>
                  {evalReport.samples.map((s) => (
                    <tr key={s.id}>
                      <td className="mono small">{s.id}</td>
                      <td className="num">{s.correct}/{s.total}</td>
                      <td className="small">
                        {Object.entries(s.mismatches).map(([f, [exp, got]]) => (
                          <div key={f}><strong>{f}</strong>: <span className="mono">{exp || '∅'}</span> → <span className="mono">{got || '∅'}</span></div>
                        ))}
                        {Object.keys(s.mismatches).length === 0 && <span className="muted">todos os campos corretos</span>}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </>
        )}
      </div>
    </section>
  )
}
