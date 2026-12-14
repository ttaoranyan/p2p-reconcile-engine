from datetime import date
from decimal import Decimal

import pytest
from pydantic import ValidationError

from schemas import ExtractedLineItem, ParsedInvoice, SurchargeItem


def make_invoice(**overrides):
    data = {
        "invoice_number": "INV-001",
        "invoice_date": "2026-11-01",
        "vendor_name": "Test Vendor",
        "po_number": "PO-001",
        "line_items": [
            {
                "description": "Diesel fuel",
                "quantity": "100",
                "uom": "EA",
                "unit_price": "1.85",
                "line_total": "185.00",
            }
        ],
        "surcharges": [],
        "raw_text": "invoice raw text",
    }
    data.update(overrides)
    return ParsedInvoice(**data)


def test_decimal_fields_are_decimals():
    invoice = make_invoice()
    item = invoice.line_items[0]
    assert isinstance(item.quantity, Decimal)
    assert isinstance(item.unit_price, Decimal)
    assert item.quantity == Decimal("100")
    assert invoice.invoice_date == date(2026, 11, 1)


def test_float_rejected_for_quantity():
    with pytest.raises(ValidationError, match="float is not allowed"):
        make_invoice(line_items=[{
            "description": "Diesel",
            "quantity": 100.5,
            "uom": "EA",
            "unit_price": "1.85",
        }])


def test_integer_and_string_accepted():
    invoice = make_invoice(line_items=[{
        "description": "Diesel",
        "quantity": 100,
        "uom": "EA",
        "unit_price": "1.85",
    }])
    assert invoice.line_items[0].quantity == Decimal("100")


def test_surcharge_item_decimal():
    surcharge = SurchargeItem(description="Fuel surcharge", amount="850.00", category="FUEL")
    assert surcharge.amount == Decimal("850.00")
    assert surcharge.category == "FUEL"


def test_surcharge_invalid_category_rejected():
    with pytest.raises(ValidationError):
        SurchargeItem(description="X", amount="10", category="INVALID")


def test_optional_fields_default():
    invoice = make_invoice()
    assert invoice.surcharges == []
    assert invoice.extracted_at is None
    assert invoice.line_items[0].sku is None
