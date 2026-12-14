-- P2P Reconcile Engine — Relational Schema
-- All monetary and quantity columns use NUMERIC(12,4) per AGENTS.md.
-- PostgreSQL 16. Executed by docker-entrypoint-initdb.d on first container start.

-- ============================================================
-- 1. VENDORS — supplier master data + cached lead-time statistics
-- ============================================================
CREATE TABLE vendors (
    id                        BIGSERIAL PRIMARY KEY,
    name                      VARCHAR(200)  NOT NULL,
    postal_code               VARCHAR(10),
    country                   VARCHAR(100),
    lead_time_mean_days       NUMERIC(12,4),
    lead_time_std_dev_days    NUMERIC(12,4),
    fred_commodity_series_id  VARCHAR(30),
    created_at                TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- ============================================================
-- 2. MATERIALS — SKU master data + UoM conversion + inventory state
-- ============================================================
CREATE TABLE materials (
    id                     BIGSERIAL PRIMARY KEY,
    sku                    VARCHAR(50)   NOT NULL UNIQUE,
    description            VARCHAR(300)  NOT NULL,
    commodity_code         VARCHAR(20),
    base_uom               VARCHAR(10)   NOT NULL DEFAULT 'EA',
    case_conversion_factor NUMERIC(12,4) NOT NULL DEFAULT 1.0000,
    avg_daily_demand       NUMERIC(12,4),
    demand_std_dev         NUMERIC(12,4),
    safety_stock           NUMERIC(12,4),
    reorder_point          NUMERIC(12,4),
    current_stock          NUMERIC(12,4) NOT NULL DEFAULT 0.0000,
    reorder_alert          BOOLEAN       NOT NULL DEFAULT FALSE,
    created_at             TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_case_factor_positive CHECK (case_conversion_factor > 0)
);

-- ============================================================
-- 3. PURCHASE_ORDERS — header + single line combined (MVP simplicity)
-- ============================================================
CREATE TABLE purchase_orders (
    id                     BIGSERIAL PRIMARY KEY,
    po_number              VARCHAR(50)   NOT NULL UNIQUE,
    vendor_id              BIGINT        NOT NULL REFERENCES vendors(id),
    material_id            BIGINT        NOT NULL REFERENCES materials(id),
    order_date             TIMESTAMP     NOT NULL,
    ordered_qty            NUMERIC(12,4) NOT NULL,
    ordered_uom            VARCHAR(10)   NOT NULL,
    agreed_unit_price      NUMERIC(12,4) NOT NULL,
    quoted_lead_time_days  NUMERIC(12,4) NOT NULL,
    currency               VARCHAR(3)    NOT NULL DEFAULT 'CAD',
    status                 VARCHAR(30)   NOT NULL DEFAULT 'OPEN',
    created_at             TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_ordered_qty_positive CHECK (ordered_qty > 0),
    CONSTRAINT chk_unit_price_positive CHECK (agreed_unit_price > 0),
    CONSTRAINT chk_lead_time_positive CHECK (quoted_lead_time_days > 0)
);

-- ============================================================
-- 4. GOODS_RECEIPTS — warehouse delivery records linked to POs
-- ============================================================
CREATE TABLE goods_receipts (
    id                     BIGSERIAL PRIMARY KEY,
    po_id                  BIGINT        NOT NULL REFERENCES purchase_orders(id),
    receipt_number         VARCHAR(50)   UNIQUE,
    received_qty           NUMERIC(12,4) NOT NULL,
    received_uom           VARCHAR(10)   NOT NULL,
    receipt_date           TIMESTAMP     NOT NULL,
    actual_lead_time_days  NUMERIC(12,4),
    created_at             TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_received_qty_positive CHECK (received_qty > 0)
);

-- ============================================================
-- 5. INVOICES — vendor invoices with raw text + LLM extraction audit
-- ============================================================
CREATE TABLE invoices (
    id                    BIGSERIAL PRIMARY KEY,
    po_id                 BIGINT        NOT NULL REFERENCES purchase_orders(id),
    goods_receipt_id      BIGINT        REFERENCES goods_receipts(id),
    invoice_number        VARCHAR(50)   NOT NULL UNIQUE,
    invoice_date          TIMESTAMP     NOT NULL,
    invoiced_qty          NUMERIC(12,4) NOT NULL,
    invoiced_uom          VARCHAR(10)   NOT NULL,
    invoiced_unit_price   NUMERIC(12,4) NOT NULL,
    surcharge_amount      NUMERIC(12,4) NOT NULL DEFAULT 0.0000,
    surcharge_description VARCHAR(200),
    match_status          VARCHAR(30),
    ai_resolution_brief   TEXT,
    raw_invoice_text      TEXT,
    extracted_json        JSONB,
    created_at            TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_invoiced_qty_positive CHECK (invoiced_qty > 0),
    CONSTRAINT chk_invoiced_price_positive CHECK (invoiced_unit_price > 0)
);

-- ============================================================
-- Indexes on foreign keys for query performance
-- ============================================================
CREATE INDEX idx_po_vendor    ON purchase_orders(vendor_id);
CREATE INDEX idx_po_material  ON purchase_orders(material_id);
CREATE INDEX idx_gr_po        ON goods_receipts(po_id);
CREATE INDEX idx_inv_po       ON invoices(po_id);
CREATE INDEX idx_inv_gr       ON invoices(goods_receipt_id);
