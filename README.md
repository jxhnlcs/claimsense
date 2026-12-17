# ClaimSense: triagem de sinistros de seguro saúde com IA

> 🇺🇸 English version: [README.en.md](README.en.md)

O ClaimSense recebe sinistros de seguro saúde (modelo americano), dá a cada um uma **nota de risco**
com um modelo de ML explicável, decide a rota (pagamento automático, analista ou unidade antifraude,
o SIU) e transforma documentos não estruturados em dados estruturados com um LLM. Toda saída de IA
é conferida antes de alguém depender dela.

**Stack:** Java 21 · Spring Boot 4 · PostgreSQL · Flyway · React 19 · TypeScript · Vite ·
Claude API (structured outputs) · JUnit 5 · Testcontainers · Vitest · Docker Compose · GitHub Actions

> Todos os dados são sintéticos. Não há nenhum dado real de paciente (PHI) neste repositório.

<img src="docs/architecture/v1.png" width="720" alt="Arquitetura">

Mais detalhes em [ARCHITECTURE.md](ARCHITECTURE.md).

## Como rodar

```bash
docker compose up --build
```

- Interface: http://localhost:3000 (fila de trabalho, entrada por documento, modelo e avaliações)
- API: http://localhost:8080/api/claims

A extração de documentos usa o Claude quando `ANTHROPIC_API_KEY` está definida (coloque num arquivo
`.env` ao lado do `docker-compose.yml`, veja `.env.example`). Sem chave, o sistema usa um extrator
determinístico por regex, então tudo funciona offline.

Testes do backend (unitários + integração com Testcontainers): `cd backend && ./mvnw verify`.
Frontend: `cd frontend && npm ci && npm test && npm run dev`.

## Glossário rápido (seguro saúde nos EUA)

| Termo | O que é |
|---|---|
| Claim / sinistro | Pedido de pagamento que o prestador (médico, hospital) envia à seguradora |
| CPT | Código do procedimento realizado (ex.: `73721` = ressonância de joelho) |
| ICD-10 (CID-10) | Código do diagnóstico (ex.: `M23.205` = lesão de menisco) |
| NPI | Identificador nacional de 10 dígitos do prestador |
| Prior auth | Autorização prévia exigida para alguns procedimentos |
| In / out of network | Prestador dentro ou fora da rede credenciada |
| SIU | Special Investigations Unit, a unidade antifraude da seguradora |
| PHI / HIPAA | Dado de saúde identificável / a lei americana que protege esse dado |

## O que ele faz

### 1. Score de risco do sinistro (classificação + explicabilidade)
- **Features** (`ml/FeatureExtractor`): valor cobrado vs. valor típico do CPT (razão em log), fora da rede,
  falta de autorização prévia, dias até o envio, volume do prestador, frequência do beneficiário,
  atendimento no fim de semana, diagnóstico que não justifica o procedimento, suspeita de duplicidade.
  Contagens assimétricas passam por `log1p`.
- **Modelo** (`ml/LogisticRegressionModel`): regressão logística com padronização e L2, treinada por
  gradiente descendente. Escolhida porque cada score se decompõe exatamente em contribuições por
  feature (log-odds), que um auditor ou um recurso do beneficiário conseguem acompanhar.
- **Avaliação** (`ml/ModelEvaluator`): 20% dos dados separados para teste, ROC AUC, precisão / recall / F1
  e matriz de confusão em três thresholds, Brier score, comparado com uma regra de negócio simples
  (AUC ≈ 0,80 contra 0,60).
- **Política por cima do modelo** (`claim/ClaimService.recommend`): o modelo ordena; as regras de negócio
  decidem o que é seguro automatizar (risco baixo, abaixo de $1.000, nenhuma regra violada → aprovação automática).

### 2. Leitura de documentos (extração com LLM em que dá para confiar)
1. **Anonimização** (`extraction/PhiRedactor`): nome, data de nascimento, SSN, endereço, telefone e e-mail
   são removidos antes de o texto sair do serviço; o ID do beneficiário vira um token reversível guardado
   só em memória (o "mínimo necessário" da HIPAA).
2. **Extração estruturada** (`extraction/ClaudeDocumentExtractor`): Claude com um JSON schema gerado a partir
   de um record Java, esforço baixo, fallback no servidor em caso de recusa, e um system prompt que trata o
   documento como dado (um dos documentos de teste traz uma tentativa de prompt injection).
3. **Validação** (`extraction/ExtractionValidator`): checagem de formato de CPT / CID-10 / NPI / datas e
   **checagem de grounding**: cada campo precisa vir com uma citação literal que exista no documento.
   Cada campo recebe confiança HIGH / MEDIUM / LOW, e campo obrigatório com LOW força revisão humana.
4. **Fallback**: se o LLM falhar, o extrator regex responde e a interface avisa.

### 3. Avaliação como funcionalidade
`POST /api/eval/extraction` roda o extrator ativo num golden set rotulado à mão
(`backend/src/main/resources/eval`) e informa a acurácia por campo. O regex acerta 83% dos campos e
50% dos documentos inteiros. Essa é a régua para qualquer mudança de prompt ou de modelo.

### 4. Fluxo e auditoria
Máquina de estados explícita (`claim/ClaimStatus`), optimistic locking, histórico de auditoria só de
inclusão com autor e nota de cada transição, motivo obrigatório para negativas, ID do beneficiário
mascarado nas respostas da API e erros no formato RFC 9457 (problem details).

## API

| Método | Caminho | Para quê |
|---|---|---|
| GET | `/api/claims?status=` | Fila de trabalho, maior risco primeiro |
| GET | `/api/claims/{id}` | Detalhe do sinistro com fatores de risco |
| GET | `/api/claims/{id}/events` | Histórico de auditoria |
| POST | `/api/claims` | Envia um sinistro → recebe score e rota |
| POST | `/api/claims/{id}/decision` | APPROVE / DENY / REQUEST_INFO |
| POST | `/api/documents/extract` | Texto do documento → campos validados (nada é gravado) |
| GET | `/api/documents/samples` | Documentos de exemplo do golden set |
| POST | `/api/eval/extraction` | Roda a avaliação da extração |
| GET | `/api/model` | Métricas, thresholds e pesos do modelo |

## O que uma versão de produção teria a mais
- Treino offline (Azure ML / Python), modelos versionados num registry, servidos por endpoint ou ONNX; monitoramento de drift.
- Tabelas de preço reais e regras clínicas (NCCI) no lugar da pequena tabela de CPT.
- OCR para PDFs escaneados (Azure Document Intelligence) antes da extração com LLM.
- Autenticação (OIDC / Entra ID) com a identidade do analista na auditoria, e criptografia em repouso para PHI.
- Azure OpenAI / Claude no Foundry por trás da mesma interface `DocumentExtractor`.
