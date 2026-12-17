export type ClaimStatus =
  | 'RECEIVED' | 'AUTO_APPROVED' | 'IN_REVIEW' | 'SIU_REFERRAL' | 'PENDING_INFO' | 'APPROVED' | 'DENIED'
export type RiskBand = 'LOW' | 'MEDIUM' | 'HIGH'
export type Decision = 'APPROVE' | 'DENY' | 'REQUEST_INFO'

export interface ClaimSummary {
  id: number
  claimNumber: string
  providerName: string
  procedureCode: string
  procedureDescription: string
  serviceDate: string
  billedAmount: number
  status: ClaimStatus
  riskScore: number | null
  riskBand: RiskBand | null
  recommendation: string | null
  topFactor: string | null
}

export interface RiskFactor {
  feature: string
  label: string
  rawValue: number
  contribution: number
}

export interface ClaimDetail {
  id: number
  claimNumber: string
  memberId: string
  providerNpi: string
  providerName: string
  serviceDate: string
  receivedAt: string
  daysToSubmit: number
  procedureCode: string
  procedureDescription: string
  typicalAmount: number | null
  diagnosisCode: string
  billedAmount: number
  inNetwork: boolean
  priorAuthNumber: string | null
  providerClaims30d: number
  memberClaims90d: number
  duplicateSuspected: boolean
  status: ClaimStatus
  allowedNext: ClaimStatus[]
  riskScore: number | null
  riskBand: RiskBand | null
  recommendation: string | null
  modelVersion: string | null
  source: string
  riskFactors: RiskFactor[]
}

export interface ClaimEvent {
  id: number
  occurredAt: string
  type: string
  actor: string
  fromStatus: ClaimStatus | null
  toStatus: ClaimStatus | null
  note: string | null
}

export type Confidence = 'HIGH' | 'MEDIUM' | 'LOW'
export interface FieldResult {
  field: string
  value: string
  confidence: Confidence
  evidence: string | null
  issues: string[]
}

export interface ExtractionResult {
  extractor: string
  fallbackUsed: boolean
  fallbackReason: string | null
  phiRedactions: number
  redactedText: string
  fields: Record<string, FieldResult>
  needsHumanReview: boolean
}

export interface SampleDocument { id: string; title: string; text: string }

export interface NewClaim {
  memberId: string
  providerNpi: string
  providerName: string
  serviceDate: string
  procedureCode: string
  diagnosisCode: string
  billedAmount: number
  inNetwork: boolean
  priorAuthNumber: string | null
}

export interface ThresholdMetrics {
  threshold: number
  truePositives: number
  falsePositives: number
  trueNegatives: number
  falseNegatives: number
  precision: number
  recall: number
  f1: number
  flaggedRate: number
}
export interface Evaluation {
  testSize: number
  positiveRate: number
  rocAuc: number
  brierScore: number
  thresholds: ThresholdMetrics[]
}
export interface ModelReport {
  version: string
  trainSize: number
  model: Evaluation
  naiveRuleBaseline: Evaluation
  weights: { feature: string; label: string; weight: number }[]
  bias: number
}

export interface EvalReport {
  extractor: string
  documents: number
  fieldAccuracy: number
  documentExactMatch: number
  accuracyByField: Record<string, number>
  samples: { id: string; correct: number; total: number; mismatches: Record<string, [string, string]>; needsHumanReview: boolean }[]
}

export class ApiError extends Error {
  readonly status: number
  constructor(status: number, message: string) {
    super(message)
    this.status = status
  }
}

async function request<T>(path: string, init?: RequestInit): Promise<T> {
  const res = await fetch(path, {
    ...init,
    headers: { 'Content-Type': 'application/json', ...init?.headers },
  })
  if (!res.ok) {
    let detail = res.statusText
    try {
      const body = await res.json()
      detail = body.detail ?? body.title ?? detail
    } catch {
      /* not JSON */
    }
    throw new ApiError(res.status, detail)
  }
  return res.json() as Promise<T>
}

export const api = {
  queue: (status?: ClaimStatus) => request<ClaimSummary[]>(`/api/claims${status ? `?status=${status}` : ''}`),
  claim: (id: number) => request<ClaimDetail>(`/api/claims/${id}`),
  events: (id: number) => request<ClaimEvent[]>(`/api/claims/${id}/events`),
  decide: (id: number, decision: Decision, note: string) =>
    request<ClaimDetail>(`/api/claims/${id}/decision`, { method: 'POST', body: JSON.stringify({ decision, note }) }),
  submit: (claim: NewClaim) =>
    request<ClaimDetail>('/api/claims?source=DOCUMENT', { method: 'POST', body: JSON.stringify(claim) }),
  samples: () => request<SampleDocument[]>('/api/documents/samples'),
  extract: (text: string) =>
    request<ExtractionResult>('/api/documents/extract', { method: 'POST', body: JSON.stringify({ text }) }),
  model: () => request<ModelReport>('/api/model'),
  evalExtraction: () => request<EvalReport>('/api/eval/extraction', { method: 'POST' }),
}
