# TASKS.md — 4-Week MVP Execution Backlog

> **Definition of Done:** A task is marked `[x]` only when code is implemented, unit tests pass (`./mvnw test` or `pytest`), and changes are committed.
> **Active Milestone:** Week 2 — Python AI & Market Sidecar

## Week 1: Java Core & PostgreSQL (`/core-erp-service`)
- [x] **[W1-1] Setup Docker Compose with PostgreSQL and Spring Boot 3 skeleton**
  - Create monorepo folders (`/core-erp-service`, `/ai-sidecar`, `/workbench-ui`, `/data`).
  - Configure `docker-compose.yml` (`postgres:16-alpine`) and `.env.example`.
  - Initialize Spring Boot 3 (Java 21) with Web, JPA, PostgreSQL, Validation, Lombok, and `/api/health`.
- [x] **[W1-2] Create relational schema & seed 20 GC procurement PO/Material records**
  - Create `schema.sql` for `vendors`, `materials`, `purchase_orders`, `goods_receipts`, `invoices`.
  - Seed 10 realistic vendors, 15 materials (with `base_uom` and `case_conversion_factor`), and 20 POs (including 4 demo failure-mode scenarios).
  - Create JPA entities (`Vendor`, `Material`, `PurchaseOrder`, `GoodsReceipt`, `Invoice`) and Spring Data repositories mapped to the 5 tables.
- [x] **[W1-3] Build BigDecimal 3-Way Match & UoM normalization service + JUnit 5 tests**
  - Implement `UnitConversionService` (`CASE`/`BOX` -> `EA`) and `ReconciliationService` (`±2%` qty, `±1%` price tolerances).
  - Assign `AUTO_APPROVED`, `PARTIAL_HOLD`, or `EXCEPTION_FLAGGED`.
  - Added `MatchStatus` enum and `ReconciliationResult` audit DTO with reason codes.
  - Write 12+ JUnit 5 edge-case tests (29 tests total: 14 UoM + 14 reconciliation + 1 health).
- [x] **[W1-4] Implement dynamic Safety Stock & ROP recalculation on late Goods Receipts**
  - Build `POST /api/goods-receipts` updating rolling vendor lead-time mean ($\bar{L}$) and std dev ($\sigma_L$).
  - Recalculate $SS = 1.65 \times \sqrt{(\bar{L}\sigma_D^2 + \bar{D}^2\sigma_L^2)}$ and $ROP$, flagging `REORDER_ALERT` when needed.
  - `BigDecimalMathService` (BigDecimal-only Newton sqrt), `SafetyStockService`, `GoodsReceiptService` (closed-loop recalc of all materials for a vendor), DTOs and controller. 15 new tests (44 total).

## Code Review Fixes (applied before W2-2)
- `@PrePersist` on all 5 JPA entities defaults `createdAt`; `Invoice.extractedJson` uses `@JdbcTypeCode(SqlTypes.JSON)`.
- `ReconciliationService` accepts `List<GoodsReceipt>`, sums normalized EA received qty, flags billing beyond received, and holds partial receipts matching the invoice.
- `GoodsReceiptService` normalizes and increments `currentStock` before reorder evaluation; lead-time std dev uses sample variance (N-1).
- `ExtractedLineItem` normalizes UoM aliases and validates `quantity * unit_price ≈ line_total` (±0.01).
- Verification: 58 JUnit tests + 23 pytest tests pass.

## Week 2: Python AI & Market Sidecar (`/ai-sidecar`)
- [x] **[W2-1] Scaffold Python FastAPI sidecar with Pydantic invoice extraction schema**
  - Define `ParsedInvoice`, `ExtractedLineItem`, and `SurchargeItem` using `Decimal`.
  - Expose `GET /health` and `POST /parse-and-analyze` on port `8001`.
  - `StrictDecimalModel` rejects `float` for all fields; accepts `int`/`str` for exact Decimal conversion. 10 pytest tests pass.
- [x] **[W2-2] Integrate LLM structured parser for messy invoice text & surcharge extraction**
  - Create 4 messy invoice text fixtures in `/data/sample_invoices/`.
  - Implement structured JSON output extraction with SKU mapping and retry handling.
  - `InvoiceParser` via `Depends`: stub by default; Gemini/OpenAI Structured Outputs (temperature 0, `<untrusted_invoice_document>` delimiters) when API key set. 3 attempts, backoff 1/2/4s with injected sleep.
  - SKU catalog (15 seeded materials, overridable) with alias + difflib fuzzy fallback. 48 pytest tests pass.
- [ ] **[W2-3] Connect live FRED API client to verify diesel/commodity price indices**
  - Fetch 90-day PPI trends (e.g., `WPS057303` No. 2 Diesel) and compute $\Delta\%$ between PO date and invoice date.
- [ ] **[W2-4] Wire Spring Boot REST call to Python sidecar & generate Exception Briefs**
  - Connect `POST /api/invoices/process` in Java to FastAPI via `RestClient` and persist `ai_resolution_brief`.

## Week 3: Streamlit Workbench UI (`/workbench-ui`)
- [ ] **[W3-1] Build Tab 1 UI: Simulate 4 invoice scenarios & PO/GR/Invoice diff table**
  - Scenario selector, 3-column PO vs. GR vs. Invoice diff table, and AI Resolution Brief action card.
- [ ] **[W3-2] Build Tab 2 UI: Plotly lead-time drift chart & dynamic Safety Stock alerts**
  - Quoted vs. actual lead-time Plotly chart and live "Simulate Late Delivery (+4 Days)" trigger.

## Week 4: Evals, Docs & Resume Polish
- [ ] **[W4-1] Run 30-invoice extraction accuracy benchmark & log metrics in README**
  - Evaluate field-level accuracy, UoM normalization accuracy, and latency across 30 test invoices.
- [ ] **[W4-2] Add Mermaid architecture diagram, demo GIF & update both resumes**
  - Record 45–60s demo walkthrough, polish `README.md`, and update SWE & GC resumes.
