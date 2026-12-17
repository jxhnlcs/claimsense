# Arquitetura

![ClaimSense v1](docs/architecture/v1.png)

Os diagramas são gerados por `docs/architecture/draw.py` e `draw_flows.py` e renderizados com
`docs/architecture/render.sh` (Python + Chrome headless). Mude o script, não o PNG.

## Fluxos

<img src="docs/architecture/flows/1-intake.png" width="760" alt="Fluxo 1: entrada e score do sinistro">

<img src="docs/architecture/flows/2-document.png" width="760" alt="Fluxo 2: entrada por documento">

<img src="docs/architecture/flows/3-review.png" width="760" alt="Fluxo 3: revisão do analista">

<img src="docs/architecture/flows/4-evals.png" width="760" alt="Fluxo 4: avaliação da extração">

## Decisões principais

| Decisão | Por quê | Custo |
|---|---|---|
| Regressão logística para o risco | Explicação exata por feature para auditores e recursos | Não pega interações não lineares que um gradient boosting pegaria |
| Modelo treinado dentro da aplicação, com dados sintéticos | Demo autossuficiente e determinística | Produção precisa de treino offline, registry de modelos e monitoramento de drift |
| Regras de negócio por cima do score | O modelo ordena; a política decide o que é automatizado | Dois lugares para mudar quando a rota muda |
| Anonimizar antes de chamar o LLM | Só o PHI mínimo necessário sai do serviço | Regex pode falhar em layouts estranhos (veja o exemplo com OCR) |
| Structured outputs + checagem de grounding | Campos tipados, e valor alucinado não passa em silêncio | As citações custam tokens de saída a mais |
| Extrator regex como fallback | O app funciona offline e sobrevive a quedas do LLM | Acurácia menor em texto livre (83% no golden set) |
| Máquina de estados explícita + auditoria | Transição inválida falha de forma visível; toda ação é rastreável | Mais código do que uma coluna de status livre |
