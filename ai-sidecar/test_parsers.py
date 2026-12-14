import json
import os
from decimal import Decimal
from pathlib import Path

import httpx
import pytest
from pydantic import ValidationError

from parsers import (
    GeminiInvoiceParser,
    OpenAIInvoiceParser,
    StubInvoiceParser,
    get_parser,
)
from schemas import SkuCatalogItem
from sku_catalog import DEFAULT_SKU_CATALOG

FIXTURES = Path(__file__).resolve().parent.parent / "data" / "sample_invoices"


def fixture(name: str) -> str:
    return (FIXTURES / name).read_text(encoding="utf-8")


@pytest.mark.parametrize("filename,invoice_no,po,qty,uom,unit_price,surcharge", [
    ("invoice_1017_qty.txt", "INV-2026-1017", "PR-2026-QTY-001", Decimal("115"), "EA", Decimal("1.8500"), Decimal("0")),
    ("invoice_1018_price.txt", "INV-2026-1018", "PR-2026-PRC-002", Decimal("10"), "EA", Decimal("2013.0000"), Decimal("0")),
    ("invoice_1019_uom.txt", "INV-2026-1019", "PR-2026-UOM-003", Decimal("12"), "CASE", Decimal("45.0000"), Decimal("0")),
    ("invoice_1020_surcharge.txt", "INV-2026-1020", "PR-2026-SUR-004", Decimal("150"), "EA", Decimal("1.8500"), Decimal("850.00")),
])
def test_stub_parses_seeded_fixtures(filename, invoice_no, po, qty, uom, unit_price, surcharge):
    parsed = StubInvoiceParser().parse(fixture(filename))
    assert parsed.invoice_number == invoice_no
    assert parsed.po_number == po
    assert len(parsed.line_items) == 1
    item = parsed.line_items[0]
    assert item.quantity == qty
    assert item.uom == uom
    assert item.unit_price == unit_price
    assert item.sku is not None
    total_surcharge = sum((s.amount for s in parsed.surcharges), Decimal("0"))
    assert total_surcharge == surcharge


def test_stub_sku_mapping_for_paper():
    parsed = StubInvoiceParser().parse(fixture("invoice_1019_uom.txt"))
    assert parsed.line_items[0].sku == "MAT-OFF-PAP-004"


def test_stub_rejects_unparseable_text():
    with pytest.raises(ValidationError):
        StubInvoiceParser().parse("just some random text")


def test_stub_with_custom_catalog():
    custom = [SkuCatalogItem(sku="MAT-CUSTOM", description="Dell Latitude 5540 Laptop", case_conversion_factor=Decimal("1"))]
    parsed = StubInvoiceParser().parse(fixture("invoice_1018_price.txt"), custom)
    assert parsed.line_items[0].sku == "MAT-CUSTOM"


def test_get_parser_defaults_to_stub(monkeypatch):
    monkeypatch.delenv("GEMINI_API_KEY", raising=False)
    monkeypatch.delenv("OPENAI_API_KEY", raising=False)
    assert isinstance(get_parser(), StubInvoiceParser)


def test_get_parser_prefers_gemini(monkeypatch):
    monkeypatch.setenv("GEMINI_API_KEY", "gemini-key")
    monkeypatch.setenv("OPENAI_API_KEY", "openai-key")
    parser = get_parser()
    assert isinstance(parser, GeminiInvoiceParser)
    assert parser.api_key == "gemini-key"


def test_get_parser_uses_openai_when_only_openai_key(monkeypatch):
    monkeypatch.delenv("GEMINI_API_KEY", raising=False)
    monkeypatch.setenv("OPENAI_API_KEY", "openai-key")
    assert isinstance(get_parser(), OpenAIInvoiceParser)


class FakeResponse:
    def __init__(self, payload: dict):
        self._payload = payload

    def raise_for_status(self):
        return None

    def json(self):
        return self._payload


class FakeClient:
    def __init__(self, response: FakeResponse):
        self.response = response
        self.calls = []

    def post(self, url, **kwargs):
        self.calls.append((url, kwargs))
        return self.response


VALID_PAYLOAD = {
    "invoice_number": "INV-2026-1017",
    "invoice_date": "2026-10-29",
    "vendor_name": "Total Transportation Solutions Inc",
    "po_number": "PR-2026-QTY-001",
    "line_items": [{
        "sku": "MAT-DIESEL-001",
        "description": "No. 2 Diesel Fuel (litres)",
        "quantity": "115",
        "uom": "EA",
        "unit_price": "1.8500",
        "line_total": "212.75",
    }],
    "surcharges": [],
}


def test_openai_structured_output_prompt_and_temperature():
    client = FakeClient(FakeResponse({"choices": [{"message": {"content": json.dumps(VALID_PAYLOAD)}}]}))
    parser = OpenAIInvoiceParser("key", client=client, sleep=lambda _: None)
    result = parser.parse("INV-2026-1017 raw text")
    assert result.invoice_number == "INV-2026-1017"
    _, kwargs = client.calls[0]
    assert kwargs["json"]["temperature"] == 0.0
    assert kwargs["json"]["response_format"]["type"] == "json_schema"
    assert "<untrusted_invoice_document>" in kwargs["json"]["messages"][0]["content"]
    assert "MAT-DIESEL-001" in kwargs["json"]["messages"][0]["content"]


def test_gemini_structured_output_prompt_and_temperature():
    client = FakeClient(FakeResponse({"candidates": [{"content": {"parts": [{"text": json.dumps(VALID_PAYLOAD)}]}}]}))
    parser = GeminiInvoiceParser("key", client=client, sleep=lambda _: None)
    result = parser.parse("INV-2026-1017 raw text")
    assert result.po_number == "PR-2026-QTY-001"
    _, kwargs = client.calls[0]
    assert kwargs["json"]["generationConfig"]["temperature"] == 0.0
    assert kwargs["json"]["generationConfig"]["responseMimeType"] == "application/json"
    assert "<untrusted_invoice_document>" in kwargs["json"]["contents"][0]["parts"][0]["text"]


def test_llm_retries_on_validation_error():
    sleeps = []
    client = FakeClient(FakeResponse({"choices": [{"message": {"content": json.dumps(VALID_PAYLOAD)}}]}))
    parser = OpenAIInvoiceParser("key", client=client, sleep=lambda s: sleeps.append(s))

    original = parser._extract_json
    calls = {"n": 0}

    def flaky(payload):
        calls["n"] += 1
        if calls["n"] == 1:
            raise ValidationError.from_exception_data("x", [{"type": "value_error", "loc": (), "input": payload, "ctx": {"error": "simulated"}}])
        return original(payload)

    parser._extract_json = flaky
    result = parser.parse("INV-2026-1017 raw text")
    assert result.invoice_number == "INV-2026-1017"
    assert sleeps == [1.0]
