-- P2P Reconcile Engine — Seed Data
-- 10 vendors, 15 materials, 20 purchase orders (16 normal + 4 demo failure scenarios)
-- Vendor names, postal codes, and descriptions modeled on open.canada.ca contract records.
-- Line-item transactions (quantities, prices, receipts, invoices) synthesized for demo purposes.

-- ============================================================
-- 1. VENDORS (10)
-- ============================================================
INSERT INTO vendors (name, postal_code, country, lead_time_mean_days, lead_time_std_dev_days, fred_commodity_series_id) VALUES
('Prospectors & Developers Association of Canada', 'M5H', 'Canada', 14.0000, 3.2000, NULL),
('National Capital Contracting Inc.',              'K2H', 'Canada', 10.0000, 2.1000, NULL),
('Total Transportation Solutions Inc',             'M1B', 'Canada', 8.0000,  2.5000, 'WPS057303'),
('Securitas Technology Canada Corp.',              'M5W', 'Canada', 12.0000, 1.8000, NULL),
('Nova Networks Inc.',                             'K2C', 'Canada', 7.0000,  1.5000, NULL),
('PureLogic IT Solutions Inc.',                    'K2M', 'Canada', 9.0000,  2.0000, NULL),
('Armstrong Fine Art Services',                    'L5S', 'Canada', 15.0000, 4.0000, NULL),
('Pacart Inc.',                                    'M4A', 'Canada', 11.0000, 2.8000, NULL),
('Indigenuity Technology Inc.',                    'K1H', 'Canada', 6.0000,  1.2000, NULL),
('MNP LLP',                                        'K1Y', 'Canada', 20.0000, 5.0000, NULL);

-- ============================================================
-- 2. MATERIALS (15)
-- base_uom always 'EA'; case_conversion_factor: 1 CASE = N EA
-- ============================================================
INSERT INTO materials (sku, description, commodity_code, base_uom, case_conversion_factor,
                       avg_daily_demand, demand_std_dev, safety_stock, reorder_point, current_stock) VALUES
('MAT-DIESEL-001', 'No. 2 Diesel Fuel (litres)',           'R109', 'EA',  1.0000, 120.0000, 25.0000, 180.0000, 500.0000, 620.0000),
('MAT-IT-LAP-002', 'Dell Latitude 5540 Laptop',            'Ooo',  'EA',  1.0000,   8.0000,  3.0000,  14.0000,  30.0000,  45.0000),
('MAT-IT-SW-003',  'Cisco Catalyst 2960 Switch',           'Ooo',  'EA',  1.0000,   3.0000,  1.5000,   8.0000,  15.0000,  22.0000),
('MAT-OFF-PAP-004','Copy Paper A4 500-sheet (reams)',      'Ooo',  'EA', 10.0000,  45.0000, 12.0000,  80.0000, 180.0000, 210.0000),
('MAT-OFF-TON-005','HP LaserJet Toner Cartridge',          'Ooo',  'EA',  8.0000,  15.0000,  5.0000,  30.0000,  60.0000,  72.0000),
('MAT-SEC-CAM-006','Axis P3245 Network Camera',            'Ooo',  'EA',  1.0000,   5.0000,  2.0000,  10.0000,  20.0000,  28.0000),
('MAT-CON-LMB-007','2x4 Lumber 8ft (pieces)',              'R010', 'EA', 20.0000,  60.0000, 18.0000, 100.0000, 250.0000, 300.0000),
('MAT-CON-HAT-008','Hard Hat CSA Approved',                'R010', 'EA', 20.0000,  20.0000,  6.0000,  40.0000,  80.0000,  95.0000),
('MAT-TRN-CRT-009','Artwork Shipping Crate (large)',       'Ooo',  'EA',  4.0000,  10.0000,  4.0000,  20.0000,  40.0000,  55.0000),
('MAT-TRN-STP-010','Palette Wrapping Film (rolls)',        'Ooo',  'EA',  6.0000,  25.0000,  8.0000,  45.0000,  90.0000, 110.0000),
('MAT-ART-CNV-011','Canvas Panel 24x36',                   'Ooo',  'EA',  6.0000,   7.0000,  3.0000,  15.0000,  28.0000,  35.0000),
('MAT-ART-FRM-012','Aluminum Frame 24x36',                 'Ooo',  'EA',  6.0000,   7.0000,  3.0000,  15.0000,  28.0000,  32.0000),
('MAT-BOU-GFT-013','Canadian Souvenir Gift Set',           'Ooo',  'EA', 12.0000,  30.0000, 10.0000,  55.0000, 120.0000, 140.0000),
('MAT-CLN-WIP-014','Disinfectant Wipes (boxes)',           'Ooo',  'EA', 12.0000,  35.0000,  9.0000,  60.0000, 130.0000, 155.0000),
('MAT-ELE-CBL-015','Cat6 Ethernet Cable 305m roll',        'Ooo',  'EA', 10.0000,  12.0000,  4.0000,  22.0000,  45.0000,  58.0000);

-- ============================================================
-- 3. PURCHASE_ORDERS (20)
-- Vendor IDs:  1=PDAC, 2=NCC, 3=TTS, 4=Securitas, 5=Nova,
--              6=PureLogic, 7=Armstrong, 8=Pacart, 9=Indigenuity, 10=MNP
-- Material IDs: 1=Diesel, 2=Laptop, 3=Switch, 4=Paper, 5=Toner,
--               6=Camera, 7=Lumber, 8=HardHat, 9=Crate, 10=Film,
--               11=Canvas, 12=Frame, 13=GiftSet, 14=Wipes, 15=Cable
-- ============================================================
INSERT INTO purchase_orders (po_number, vendor_id, material_id, order_date, ordered_qty, ordered_uom,
                             agreed_unit_price, quoted_lead_time_days, currency, status) VALUES
-- 16 NORMAL scenarios (clean 3-way match within tolerances)
('PR-102502', 3,  1, '2026-10-01 08:00:00', 100.0000, 'EA',  1.8500, 10.0000, 'CAD', 'CLOSED'),
('PR-102507', 5,  2, '2026-10-02 09:30:00',  10.0000, 'EA', 1899.0000,  7.0000, 'CAD', 'CLOSED'),
('PR-102541', 6,  3, '2026-10-03 10:15:00',   5.0000, 'EA',  899.0000,  9.0000, 'CAD', 'CLOSED'),
('PR-102546', 2,  7, '2026-10-04 11:00:00',  80.0000, 'EA',   12.5000, 12.0000, 'CAD', 'CLOSED'),
('C-2026-2027-Q3-00002', 1, 13, '2026-10-05 13:00:00', 60.0000, 'EA',  24.0000, 15.0000, 'CAD', 'CLOSED'),
('PR-102560', 4,  6, '2026-10-06 08:45:00',   8.0000, 'EA',  425.0000, 12.0000, 'CAD', 'CLOSED'),
('PR-102570', 9, 15, '2026-10-07 14:20:00',  20.0000, 'EA',  145.0000,  6.0000, 'CAD', 'CLOSED'),
('PR-102580', 7,  9, '2026-10-08 09:00:00',  15.0000, 'EA',   88.0000, 14.0000, 'CAD', 'CLOSED'),
('PR-102590', 8, 10, '2026-10-09 10:30:00',  30.0000, 'EA',   34.0000, 11.0000, 'CAD', 'CLOSED'),
('PR-102600', 10, 5, '2026-10-10 15:00:00',  24.0000, 'EA',   68.0000, 18.0000, 'CAD', 'CLOSED'),
('PR-102610', 3,  1, '2026-10-12 08:00:00', 120.0000, 'EA',   1.8500, 10.0000, 'CAD', 'CLOSED'),
('PR-102620', 5, 15, '2026-10-13 11:30:00',  18.0000, 'EA',  145.0000,  7.0000, 'CAD', 'CLOSED'),
('PR-102630', 6,  2, '2026-10-14 09:15:00',   4.0000, 'EA', 1899.0000,  9.0000, 'CAD', 'CLOSED'),
('PR-102640', 2,  8, '2026-10-15 10:00:00',  40.0000, 'EA',   22.0000, 12.0000, 'CAD', 'CLOSED'),
('PR-102650', 4,  6, '2026-10-16 13:45:00',   6.0000, 'EA',  425.0000, 12.0000, 'CAD', 'CLOSED'),
('PR-102660', 9,  3, '2026-10-17 08:30:00',   3.0000, 'EA',  899.0000,  6.0000, 'CAD', 'CLOSED'),

-- 4 FAILURE-MODE scenarios
-- S1: Quantity variance — GR and invoice exceed PO by 15% (tolerance is ±2%)
('PR-2026-QTY-001', 3, 1, '2026-10-18 09:00:00', 100.0000, 'EA', 1.8500, 10.0000, 'CAD', 'CLOSED'),
-- S2: Price variance — invoice price is 6% above agreed (tolerance is ±1%)
('PR-2026-PRC-002', 5, 2, '2026-10-19 10:00:00',  10.0000, 'EA', 1899.0000, 7.0000, 'CAD', 'CLOSED'),
-- S3: UoM mismatch — PO in EA, invoice in CASE.
--     Material 4 (Paper): 1 CASE = 10 EA, PO 100 EA @ 4.5000/EA.
--     Invoice 12 CASE @ 45.0000/CASE = 120 EA @ 4.5000/EA after conversion.
--     Price matches; only quantity is 20% over → EXCEPTION_FLAGGED.
('PR-2026-UOM-003', 10, 4, '2026-10-20 11:00:00', 100.0000, 'EA', 4.5000, 18.0000, 'CAD', 'CLOSED'),
-- S4: Unapproved surcharge — invoice has CAD 850 fuel surcharge with no FRED verification
('PR-2026-SUR-004', 3, 1, '2026-10-21 14:00:00', 150.0000, 'EA', 1.8500, 10.0000, 'CAD', 'CLOSED');

-- ============================================================
-- 4. GOODS_RECEIPTS (20 — one per PO)
-- Normal scenarios: qty matches PO exactly, lead time within ~1 day of quote
-- S1: received 115 EA vs PO 100 EA (15% over)
-- S2: received 10 EA (matches PO — price mismatch is invoice-only)
-- S3: received 100 EA (matches PO — UoM mismatch is invoice-only)
-- S4: received 150 EA (matches PO — surcharge is invoice-only)
-- ============================================================
INSERT INTO goods_receipts (po_id, received_qty, received_uom, receipt_date, actual_lead_time_days) VALUES
-- Normal receipts (PO IDs 1-16)
(1,  100.0000, 'EA', '2026-10-11 10:00:00', 10.0833),
(2,   10.0000, 'EA', '2026-10-09 11:00:00',  7.0833),
(3,    5.0000, 'EA', '2026-10-12 12:00:00',  9.0833),
(4,   80.0000, 'EA', '2026-10-16 10:00:00', 12.0000),
(5,   60.0000, 'EA', '2026-10-20 10:00:00', 15.0833),
(6,    8.0000, 'EA', '2026-10-18 10:00:00', 12.0833),
(7,   20.0000, 'EA', '2026-10-13 10:00:00',  6.0833),
(8,   15.0000, 'EA', '2026-10-22 10:00:00', 14.0833),
(9,   30.0000, 'EA', '2026-10-20 10:00:00', 11.0833),
(10,  24.0000, 'EA', '2026-10-28 10:00:00', 18.0833),
(11, 120.0000, 'EA', '2026-10-22 10:00:00', 10.0833),
(12,  18.0000, 'EA', '2026-10-20 10:00:00',  7.0833),
(13,   4.0000, 'EA', '2026-10-23 10:00:00',  9.0833),
(14,  40.0000, 'EA', '2026-10-27 10:00:00', 12.0000),
(15,   6.0000, 'EA', '2026-10-28 10:00:00', 12.0833),
(16,   3.0000, 'EA', '2026-10-23 10:00:00',  6.0833),
-- Failure scenarios (PO IDs 17-20)
(17, 115.0000, 'EA', '2026-10-28 10:00:00', 10.0833),  -- S1: 15% over-receipt
(18,  10.0000, 'EA', '2026-10-26 10:00:00',  7.0833),  -- S2: qty OK
(19, 100.0000, 'EA', '2026-11-07 10:00:00', 18.0833),  -- S3: qty OK (late delivery)
(20, 150.0000, 'EA', '2026-10-31 10:00:00', 10.0833);  -- S4: qty OK

-- ============================================================
-- 5. INVOICES (20 — one per PO)
-- Normal: qty/price match PO within tolerance, surcharge = 0
-- S1: invoice qty 115 EA (matches inflated GR, exceeds PO by 15%)
-- S2: invoice unit price 2013.00 (6% above 1899.00)
-- S3: invoice qty 12 CASE with invoiced_unit_price 4.50 (CASE price, equals 120 EA vs 100 EA PO)
-- S4: surcharge 850.00 "Fuel surcharge - October 2026"
-- ============================================================
INSERT INTO invoices (po_id, goods_receipt_id, invoice_number, invoice_date, invoiced_qty, invoiced_uom,
                      invoiced_unit_price, surcharge_amount, surcharge_description, match_status) VALUES
-- Normal invoices (PO IDs 1-16; GR IDs 1-16)
(1,  1,  'INV-2026-1001', '2026-10-12 09:00:00', 100.0000, 'EA',   1.8500, 0.0000, NULL, 'AUTO_APPROVED'),
(2,  2,  'INV-2026-1002', '2026-10-10 09:00:00',  10.0000, 'EA', 1899.0000, 0.0000, NULL, 'AUTO_APPROVED'),
(3,  3,  'INV-2026-1003', '2026-10-13 09:00:00',   5.0000, 'EA',  899.0000, 0.0000, NULL, 'AUTO_APPROVED'),
(4,  4,  'INV-2026-1004', '2026-10-17 09:00:00',  80.0000, 'EA',   12.5000, 0.0000, NULL, 'AUTO_APPROVED'),
(5,  5,  'INV-2026-1005', '2026-10-21 09:00:00',  60.0000, 'EA',   24.0000, 0.0000, NULL, 'AUTO_APPROVED'),
(6,  6,  'INV-2026-1006', '2026-10-19 09:00:00',   8.0000, 'EA',  425.0000, 0.0000, NULL, 'AUTO_APPROVED'),
(7,  7,  'INV-2026-1007', '2026-10-14 09:00:00',  20.0000, 'EA',  145.0000, 0.0000, NULL, 'AUTO_APPROVED'),
(8,  8,  'INV-2026-1008', '2026-10-23 09:00:00',  15.0000, 'EA',   88.0000, 0.0000, NULL, 'AUTO_APPROVED'),
(9,  9,  'INV-2026-1009', '2026-10-21 09:00:00',  30.0000, 'EA',   34.0000, 0.0000, NULL, 'AUTO_APPROVED'),
(10, 10, 'INV-2026-1010', '2026-10-29 09:00:00',  24.0000, 'EA',   68.0000, 0.0000, NULL, 'AUTO_APPROVED'),
(11, 11, 'INV-2026-1011', '2026-10-23 09:00:00', 120.0000, 'EA',   1.8500, 0.0000, NULL, 'AUTO_APPROVED'),
(12, 12, 'INV-2026-1012', '2026-10-21 09:00:00',  18.0000, 'EA',  145.0000, 0.0000, NULL, 'AUTO_APPROVED'),
(13, 13, 'INV-2026-1013', '2026-10-24 09:00:00',   4.0000, 'EA', 1899.0000, 0.0000, NULL, 'AUTO_APPROVED'),
(14, 14, 'INV-2026-1014', '2026-10-28 09:00:00',  40.0000, 'EA',   22.0000, 0.0000, NULL, 'AUTO_APPROVED'),
(15, 15, 'INV-2026-1015', '2026-10-29 09:00:00',   6.0000, 'EA',  425.0000, 0.0000, NULL, 'AUTO_APPROVED'),
(16, 16, 'INV-2026-1016', '2026-10-24 09:00:00',   3.0000, 'EA',  899.0000, 0.0000, NULL, 'AUTO_APPROVED'),

-- Failure scenario invoices (PO IDs 17-20; GR IDs 17-20)
(17, 17, 'INV-2026-1017', '2026-10-29 09:00:00', 115.0000, 'EA',   1.8500,   0.0000, NULL,                          'EXCEPTION_FLAGGED'),
(18, 18, 'INV-2026-1018', '2026-10-27 09:00:00',  10.0000, 'EA', 2013.0000,   0.0000, NULL,                          'EXCEPTION_FLAGGED'),
(19, 19, 'INV-2026-1019', '2026-11-08 09:00:00',  12.0000, 'CASE', 45.0000,   0.0000, NULL,                          'EXCEPTION_FLAGGED'),
(20, 20, 'INV-2026-1020', '2026-11-01 09:00:00', 150.0000, 'EA',   1.8500, 850.0000, 'Fuel surcharge - October 2026', 'EXCEPTION_FLAGGED');

-- ============================================================
-- Reset sequences so future inserts don't collide with seeded IDs
-- ============================================================
SELECT setval('vendors_id_seq',        10, true);
SELECT setval('materials_id_seq',      15, true);
SELECT setval('purchase_orders_id_seq', 20, true);
SELECT setval('goods_receipts_id_seq',  20, true);
SELECT setval('invoices_id_seq',        20, true);
