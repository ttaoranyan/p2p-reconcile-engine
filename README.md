# p2p-reconcile-engine

**Hybrid Java/Python Procure-to-Pay (P2P) reconciliation and dynamic inventory engine automating 3-way invoice matching, FRED market index validation, and lead-time safety stock adjustments.**

![Java](https://img.shields.io/badge/Java-21-orange)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-3.x-brightgreen)
![Python](https://img.shields.io/badge/Python-3.12-blue)
![FastAPI](https://img.shields.io/badge/FastAPI-0.115+-teal)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-royalblue)
![Docker](https://img.shields.io/badge/Docker-Compose-2496ED)

---

## The Problem
In physical supply chains, **Procurement**, **Warehouse Receiving**, and **Accounts Payable** frequently operate in disconnected silos, creating two costly blind spots:
1. **Manual 3-Way Match Bottlenecks:** Vendor invoices rarely match Purchase Orders (POs) and Goods Receipts (GRs) cleanly due to partial deliveries, unit-of-measure mismatches (`Cases` vs. `Eaches`), and unapproved fuel/commodity surcharges.
2. **Static Inventory Buffers:** When suppliers deliver late, ERP safety stock and reorder points ($ROP$) remain static—leading to preventable stockouts.

## How It Works
`p2p-reconcile-engine` pairs **deterministic enterprise accounting rules** with **applied AI and live macroeconomic validation**:
- **Hybrid AI + Deterministic Core:** A Python/FastAPI sidecar uses structured LLM outputs (Pydantic) to parse unstructured vendor invoices, while a Java 21 / Spring Boot core enforces strict `BigDecimal` tolerances (`±2%` quantity, `±1%` price) and unit-of-measure conversions.
- **Real-World Market Verification:** When an unexpected fuel or raw-material surcharge appears, the sidecar queries the **FRED API** (Federal Reserve Economic Data Producer Price Indices) to check whether commodity costs actually spiked since the PO was issued, drafting an audit-ready **Exception Resolution Brief**.
- **Closed-Loop Safety Stock Optimization:** Every logged Goods Receipt updates the vendor's empirical lead-time mean ($\bar{L}$) and standard deviation ($\sigma_L$), automatically recalculating SKU **Safety Stock** and **Reorder Points**.

## System Architecture

![System Architecture](architecture.png)

## Implementation Status

**Implemented now (Week 1 complete, Week 2 in progress):**
- PostgreSQL schema + 20 seeded POs/GRs/invoices covering 4 failure scenarios.
- Java 21 / Spring Boot core: BigDecimal 3-way match with UoM normalization, tiered statuses, dynamic Safety Stock & ROP recalculation, transactional goods-receipt API with idempotency and pessimistic locking, H2 integration test.
- Python FastAPI sidecar: Decimal-safe Pydantic schemas, invoice parsing via stub or Gemini/OpenAI Structured Outputs, SKU catalog with fuzzy fallback, retry with backoff, shared HTTP client.

**Upcoming (Week 2 remaining):**
- FRED PPI market verification and commodity-price spike detection (W2-3).
- Java → sidecar integration (`POST /api/invoices/process`) and persisted `ai_resolution_brief` (W2-4).
- Streamlit workbench UI (Week 3).

See `TASKS.md` for the full checklist and acceptance criteria.
