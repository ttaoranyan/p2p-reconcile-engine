# AGENTS.md — Workspace Rules & Architecture Guardrails

## 0. Git & Execution Safety (CRITICAL)
- NEVER run `git commit` or `git push` automatically. Leave all changes unstaged/staged for human review.
- Before writing code for any task, briefly state your plan and wait for confirmation if architectural choices are ambiguous.

## 1. Project Identity & Stack
- **Project:** `p2p-reconcile-engine` — Hybrid Java/Python Procure-to-Pay (P2P) 3-way matching and dynamic safety stock engine.
- **Directory Layout:**
  - `/core-erp-service`: Java 21 + Spring Boot 3 + Spring Data JPA + PostgreSQL (`pom.xml`, Maven Wrapper `./mvnw`).
  - `/ai-sidecar`: Python 3.12 + FastAPI + Pydantic v2 + `httpx` (`requirements.txt`).
  - `/workbench-ui`: Python 3.12 + Streamlit + Plotly + Pandas (`app.py`).
  - `/data`: Realistic seed data modeled on Government of Canada open procurement records and sample messy invoice fixtures.

## 2. Non-Negotiable Engineering Guardrails
1. **Strict Financial Precision:** NEVER use `float` or `double` for currency, unit prices, tolerances, or inventory quantities. Always use `java.math.BigDecimal` (`RoundingMode.HALF_UP`) in Java, `decimal.Decimal` in Python, and `NUMERIC(12,4)` in PostgreSQL.
2. **Separation of AI vs. Deterministic Rules:** NEVER let an LLM perform 3-way matching arithmetic, UoM conversions, or tolerance checks. The Python LLM sidecar strictly extracts structured JSON (`ParsedInvoice`) and drafts plain-English resolution briefs; Java owns all accounting rules and state transitions.
3. **Domain Naming Consistency:** Use SAP Materials Management-inspired domain entities across DB tables, Java entities, and Python schemas: `Vendor`, `Material`, `PurchaseOrder`, `GoodsReceipt`, and `Invoice`.
4. **Test-Driven Verification:** Every business rule change in Java requires corresponding **JUnit 5** tests; every parser/API client change in Python requires **pytest** unit tests.

## 3. Standard Build & Verification Commands
- **Start Infrastructure:** `docker-compose up -d`
- **Run Java Tests:** `cd core-erp-service && ./mvnw test`
- **Run Python Sidecar Tests:** `cd ai-sidecar && pytest`
- **Run FastAPI Locally:** `cd ai-sidecar && uvicorn main:app --reload --port 8001`
- **Run Streamlit UI:** `cd workbench-ui && streamlit run app.py`
