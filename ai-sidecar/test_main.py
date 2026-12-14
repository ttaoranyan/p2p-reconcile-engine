from pathlib import Path

from fastapi.testclient import TestClient

from main import app, get_injected_parser
from parsers import StubInvoiceParser

client = TestClient(app)
app.dependency_overrides[get_injected_parser] = lambda: StubInvoiceParser()

FIXTURE = (Path(__file__).resolve().parent.parent / "data" / "sample_invoices" / "invoice_1017_qty.txt").read_text(encoding="utf-8")


def test_health():
    response = client.get("/health")
    assert response.status_code == 200
    body = response.json()
    assert body["status"] == "UP"
    assert body["service"] == "ai-sidecar"
    assert "timestamp" in body


def test_parse_and_analyze_real_fixture():
    response = client.post("/parse-and-analyze", json={
        "raw_invoice_text": FIXTURE,
    })
    assert response.status_code == 200
    body = response.json()
    assert body["status"] == "PARSED"
    assert body["fred_analysis"] is None
    assert body["ai_resolution_brief"] is None
    parsed = body["parsed_invoice"]
    assert parsed["invoice_number"] == "INV-2026-1017"
    assert parsed["po_number"] == "PR-2026-QTY-001"
    assert parsed["line_items"][0]["quantity"] == "115"
    assert parsed["line_items"][0]["sku"] == "MAT-DIESEL-001"


def test_parse_and_analyze_blank_text_rejected():
    response = client.post("/parse-and-analyze", json={"raw_invoice_text": "   "})
    assert response.status_code == 400
    assert "must not be blank" in response.json()["detail"]


def test_parse_and_analyze_missing_text_rejected():
    response = client.post("/parse-and-analyze", json={})
    assert response.status_code == 422


def test_parse_and_analyze_unparseable_text_returns_422():
    response = client.post("/parse-and-analyze", json={"raw_invoice_text": "random text"})
    assert response.status_code == 422


def test_parse_and_analyze_custom_catalog():
    response = client.post("/parse-and-analyze", json={
        "raw_invoice_text": FIXTURE,
        "sku_catalog": [{
            "sku": "MAT-CUSTOM",
            "description": "No. 2 Diesel Fuel (litres)",
            "case_conversion_factor": "1",
        }],
    })
    assert response.status_code == 200
    assert response.json()["parsed_invoice"]["line_items"][0]["sku"] == "MAT-CUSTOM"
