from fastapi.testclient import TestClient

from main import app

client = TestClient(app)


def test_health():
    response = client.get("/health")
    assert response.status_code == 200
    body = response.json()
    assert body["status"] == "UP"
    assert body["service"] == "ai-sidecar"
    assert "timestamp" in body


def test_parse_and_analyze_scaffold():
    response = client.post("/parse-and-analyze", json={
        "raw_invoice_text": "INVOICE FROM TEST VENDOR",
        "po_number": "PO-001",
    })
    assert response.status_code == 200
    body = response.json()
    assert body["status"] == "NOT_IMPLEMENTED"
    assert body["parsed_invoice"] is None


def test_parse_and_analyze_blank_text_rejected():
    response = client.post("/parse-and-analyze", json={
        "raw_invoice_text": "   ",
    })
    assert response.status_code == 400
    assert "must not be blank" in response.json()["detail"]


def test_parse_and_analyze_missing_text_rejected():
    response = client.post("/parse-and-analyze", json={})
    assert response.status_code == 422
