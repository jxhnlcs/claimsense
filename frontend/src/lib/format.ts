import type { ClaimStatus, RiskBand } from '../api'

const usd = new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD' })

export const money = (n: number) => usd.format(n)
export const pct = (n: number, digits = 0) => `${(n * 100).toFixed(digits)}%`
export const date = (iso: string) =>
  new Date(iso.length === 10 ? `${iso}T00:00:00` : iso).toLocaleDateString('pt-BR', {
    day: '2-digit', month: 'short', year: 'numeric',
  })

export const statusLabel: Record<ClaimStatus, string> = {
  RECEIVED: 'Recebido',
  AUTO_APPROVED: 'Aprovado automático',
  IN_REVIEW: 'Em análise',
  SIU_REFERRAL: 'Enviado ao SIU',
  PENDING_INFO: 'Aguardando informação',
  APPROVED: 'Aprovado',
  DENIED: 'Negado',
}

export function bandOf(score: number | null): RiskBand | null {
  if (score == null) return null
  if (score >= 0.7) return 'HIGH'
  if (score >= 0.3) return 'MEDIUM'
  return 'LOW'
}

/** Leitura em linguagem simples de uma contribuição em log-odds, para analistas que não são cientistas de dados. */
export function describeContribution(c: number): string {
  const odds = Math.exp(c)
  if (Math.abs(c) < 0.05) return 'sem efeito real'
  return c > 0 ? `aumenta a chance ×${odds.toFixed(1)}` : `reduz a chance ×${(1 / odds).toFixed(1)}`
}
