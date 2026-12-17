#!/usr/bin/env python3
"""One map per flow (docs/architecture/flows/*.svg), in the same style as v1.svg: only the boxes the
flow touches, arrows numbered in order.
Run: docs/architecture/render.sh"""
import os, sys
sys.path.insert(0, os.path.dirname(__file__))
from draw import box, arrow, svg  # also redraws v1, unchanged

OUT = os.path.join(os.path.dirname(__file__), "flows")
os.makedirs(OUT, exist_ok=True)
def save(name, w, h, title, sub, parts):
    open(os.path.join(OUT, name + ".svg"), "w", encoding="utf-8").write(svg(w, h, title, sub, "".join(parts)))

provider = lambda x, y, cap=None: box(x, y, "Prestadores", "EDI · clientes da API", "slate", cap, icons=("globe",))
examiner = lambda x, y, cap=None: box(x, y, "Analista", "navegador", "slate", cap, icons=("user",))
web = lambda x, y, cap=None: box(x, y, "Interface web", "React · nginx", "indigo", cap, icons=("monitor",), kind="part")
claims = lambda x, y, cap=None: box(x, y, "API de sinistros", "entrada · rota · auditoria", "indigo", cap, icons=("terminal",), kind="part")
model = lambda x, y, cap=None: box(x, y, "Modelo de risco", "score · explicação", "teal", cap, icons=("gauge",), kind="part")
pipeline = lambda x, y, cap=None: box(x, y, "Documentos", "anonimiza · extrai · confere", "indigo", cap, icons=("file",), kind="part")
evals = lambda x, y, cap=None: box(x, y, "Avaliador", "golden set", "purple", cap, icons=("check",), kind="part")
db = lambda x, y, cap=None: box(x, y, "PostgreSQL", "sinistros · fatores · eventos", "red", cap, icons=("database",))
claude = lambda x, y, cap=None: box(x, y, "Claude API", "saída estruturada", "teal", cap, icons=("claude",), kind="api")

# 1. intake + scoring
save("1-intake", 1160, 540, "Fluxo 1 · Entrada e score do sinistro",
     "O histórico é lido antes de gravar o sinistro, então o modelo vê o mesmo que um analista veria; quem decide o que é automático é a política, não o modelo.", [
    provider(40, 250), claims(460, 250), model(880, 120), db(880, 380, "auditoria: RECEIVED · SCORED · ROUTED"),
    arrow([(260, 282), (460, 282)], "1. POST /api/claims", flow="intake"),
    arrow([(570, 250), (570, 152), (880, 152)], "3. features → score", at=0.55, flow="intake"),
    arrow([(570, 314), (570, 412), (880, 412)], "2. histórico · 4. grava + rota", at=0.55, flow="intake"),
])

# 2. document intake
save("2-document", 1580, 470, "Fluxo 2 · Entrada por documento",
     "Os dados pessoais (PHI) saem antes de o texto deixar o serviço; a resposta do Claude é só um rascunho até cada campo ser conferido no documento.", [
    examiner(40, 190), web(460, 190), pipeline(880, 190), claude(1300, 190),
    arrow([(260, 222), (460, 222)], "1. cola documento", flow="doc"),
    arrow([(680, 222), (880, 222)], "2. extrai", flow="doc"),
    arrow([(1100, 206), (1300, 206)], "3. texto anonimizado", flow="doc", dy=-22),
    arrow([(1300, 238), (1100, 238)], "4. JSON tipado + citações", flow="doc", dy=22),
    arrow([(990, 254), (990, 340), (570, 340), (570, 254)], "5. campos + confiança (citação · formatos) · fallback regex se falhar", at=0.5, flow="doc"),
])

# 3. examiner review
save("3-review", 1580, 420, "Fluxo 3 · Revisão do analista",
     "Maior risco primeiro; cada decisão é uma transição de estado validada, com autor e motivo no histórico de auditoria.", [
    examiner(40, 160), web(460, 160), claims(880, 160), db(1300, 160),
    arrow([(260, 192), (460, 192)], "1. abre a fila", flow="review"),
    arrow([(680, 192), (880, 192)], "2. fila · 4. decide", flow="review"),
    arrow([(1100, 176), (1300, 176)], "3. lê", flow="review", dy=-22),
    arrow([(1100, 208), (1300, 208)], "5. novo status + evento", flow="review", dy=22),
])

# 4. evals
save("4-evals", 1160, 420, "Fluxo 4 · Avaliação da extração",
     "O mesmo pipeline da produção, rodando em documentos rotulados à mão: a nota a superar antes de lançar uma mudança de prompt ou de modelo.", [
    web(40, 160), evals(460, 160, "acurácia por campo · documentos exatos"), pipeline(880, 160),
    arrow([(260, 192), (460, 192)], "1. roda avaliação", flow="evals"),
    arrow([(680, 176), (880, 176)], "2. cada documento", flow="evals", dy=-22),
    arrow([(880, 208), (680, 208)], "3. campos", flow="evals", dy=22),
])
print("flows ok")
