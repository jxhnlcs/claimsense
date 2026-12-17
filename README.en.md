# ClaimSense: AI-assisted health insurance claims triage

> 🇧🇷 Versão principal em português: [README.md](README.md). The web UI and the flow diagrams are currently in Portuguese.

ClaimSense takes in health insurance claims, scores each one for risk with an explainable ML model,
routes it to auto-approval, an examiner or the Special Investigations Unit (SIU), and turns
unstructured claim documents into structured data with an LLM. Every AI output is checked before
anyone relies on it.

**Stack:** Java 21 · Spring Boot 4 · PostgreSQL · Flyway · React 19 · TypeScript · Vite ·
Claude API (structured outputs) · JUnit 5 · Testcontainers · Vitest · Docker Compose · GitHub Actions

> All data is synthetic. No real PHI anywhere in this repository.

<img src="docs/architecture/v1.en.png" width="720" alt="ClaimSense architecture: providers and the claims examiner reach a Spring Boot API with a claims API, risk model, document extraction and evaluator; it stores data in PostgreSQL and calls the Claude API for documents">

More in [ARCHITECTURE.md](ARCHITECTURE.md) (Portuguese). Leia em português: [README.md](README.md).

## Run it

```bash
docker compose up --build
```

- UI: http://localhost:3000 (work queue, document intake, model & evals)
- API: http://localhost:8080/api/claims

Document extraction uses Claude when `ANTHROPIC_API_KEY` is set (put it in a `.env` file next to
`docker-compose.yml`). Without a key it falls back to a deterministic regex extractor, so the whole
app runs offline.

Backend tests (unit + Testcontainers integration): `cd backend && ./mvnw verify`.
Frontend: `cd frontend && npm ci && npm test && npm run dev`.

## What it does

### 1. Claim risk scoring (classification + explainability)
- **Features** (`ml/FeatureExtractor`): billed amount vs. the typical amount for the CPT code (log ratio),
  out-of-network, missing prior authorization, days to submit, provider volume, member frequency,
  weekend service, diagnosis/procedure mismatch, suspected duplicate. Skewed counts go through `log1p`.
- **Model** (`ml/LogisticRegressionModel`): logistic regression with standardization and L2,
  trained by gradient descent. Chosen because every score breaks down exactly into per-feature
  contributions (log-odds), which an auditor or a member appeal can follow.
- **Evaluation** (`ml/ModelEvaluator`): held-out 20% test set, ROC AUC, precision / recall / F1 and
  confusion matrices at three thresholds, Brier score, compared with a naive business rule
  (AUC ≈ 0.80 vs. 0.60).
- **Policy on top of the model** (`claim/ClaimService.recommend`): the model ranks; business rules
  decide what is safe to automate (low risk, under $1,000, no rule hits → auto-approve).

### 2. Document intelligence (LLM extraction you can trust)
1. **De-identification** (`extraction/PhiRedactor`): names, DOB, SSN, address, phone and email are
   removed before text leaves the service; the member ID becomes a reversible token kept only in
   memory (HIPAA "minimum necessary").
2. **Structured extraction** (`extraction/ClaudeDocumentExtractor`): Claude with a JSON schema derived
   from a Java record, low effort, server-side refusal fallbacks, and a system prompt that treats the
   document as data (one golden-set sample contains a prompt-injection attempt).
3. **Validation** (`extraction/ExtractionValidator`): CPT / ICD-10 / NPI / date format checks plus
   a **grounding check**: every field must come with a verbatim quote that exists in the document.
   Each field gets HIGH / MEDIUM / LOW confidence, and LOW required fields force human review.
4. **Fallback**: if the LLM fails, the regex extractor answers and the UI says so.

### 3. Evals as a feature
`POST /api/eval/extraction` runs the active extractor over a hand-labelled golden set
(`backend/src/main/resources/eval`) and reports field-level accuracy. The regex baseline scores 83%
field accuracy and 50% fully correct documents. That is the bar for any prompt or model change.

### 4. Workflow and audit
Explicit state machine (`claim/ClaimStatus`), optimistic locking, an append-only audit trail of every
transition with actor and note, a mandatory reason for denials, member IDs masked in API responses,
and RFC 9457 problem details for errors.

## API

| Method | Path | Purpose |
|---|---|---|
| GET | `/api/claims?status=` | Work queue, highest risk first |
| GET | `/api/claims/{id}` | Claim detail with risk factors |
| GET | `/api/claims/{id}/events` | Audit trail |
| POST | `/api/claims` | Submit a claim → scored and routed |
| POST | `/api/claims/{id}/decision` | APPROVE / DENY / REQUEST_INFO |
| POST | `/api/documents/extract` | Document text → validated fields (nothing stored) |
| GET | `/api/documents/samples` | Golden-set sample documents |
| POST | `/api/eval/extraction` | Run the extraction eval |
| GET | `/api/model` | Model metrics, thresholds and weights |

## What production would add
- Train offline (Azure ML / Python), register versioned models, serve via an endpoint or ONNX; monitor drift.
- Real fee schedules and clinical edits (NCCI) instead of the small CPT table.
- OCR for scanned PDFs (Azure Document Intelligence) before LLM extraction.
- Auth (OIDC / Entra ID) with the examiner identity in the audit trail, and encryption at rest for PHI.
- Azure OpenAI / Claude on Foundry behind the same `DocumentExtractor` interface.
