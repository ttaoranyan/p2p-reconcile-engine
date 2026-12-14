from decimal import Decimal
from datetime import date, datetime
from typing import Literal

from pydantic import BaseModel, ConfigDict, Field, field_validator


class StrictDecimalModel(BaseModel):
    """
    Base model that rejects float values for any Decimal field.
    Accepts int and str (both convert exactly to Decimal) but never float,
    preserving the AGENTS.md guardrail against binary floating-point.
    """

    model_config = ConfigDict()

    @field_validator("*", mode="before")
    @classmethod
    def reject_floats(cls, value):
        if isinstance(value, float):
            raise ValueError("float is not allowed for financial fields; use Decimal, int, or str")
        return value


class SurchargeItem(StrictDecimalModel):
    """An unexpected charge on the invoice (fuel, commodity, freight, etc.)."""

    description: str
    amount: Decimal
    category: Literal["FUEL", "COMMODITY", "FREIGHT", "OTHER"] = "OTHER"


class ExtractedLineItem(StrictDecimalModel):
    """One line item parsed from unstructured invoice text."""

    sku: str | None = None
    description: str
    quantity: Decimal
    uom: str
    unit_price: Decimal
    line_total: Decimal | None = None


class ParsedInvoice(StrictDecimalModel):
    """Structured extraction result from an LLM parsing messy invoice text."""

    invoice_number: str
    invoice_date: date
    vendor_name: str
    po_number: str
    line_items: list[ExtractedLineItem]
    surcharges: list[SurchargeItem] = Field(default_factory=list)
    raw_text: str
    extracted_at: datetime | None = None
