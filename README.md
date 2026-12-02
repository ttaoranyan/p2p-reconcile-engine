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

```mermaid
flowchart LR
    UI[Streamlit Workbench UI] -->|REST| CORE[Core ERP Service<br/>Java 21 + Spring Boot 3]
    CORE <-->|JPA / BigDecimal| DB[(PostgreSQL)]
    CORE <-->|REST / JSON| AI[AI & Market Sidecar<br/>Python + FastAPI]
    AI -->|Structured Outputs| LLM[LLM Parser & Brief Generator]
    AI -->|PPI Indices| FRED[FRED Economic API]
```
