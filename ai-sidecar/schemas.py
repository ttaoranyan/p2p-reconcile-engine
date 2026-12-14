from decimal import Decimal, ROUND_HALF_UP
from datetime import date, datetime
from typing import Literal

from pydantic import BaseModel, ConfigDict, Field, field_validator, model_validator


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


UOM_ALIASES = {
    "pcs": "EA", "pc": "EA", "each": "EA", "ea": "EA", "unit": "EA", "units": "EA",
    "cases": "CASE", "case": "CASE",
    "boxes": "BOX", "box": "BOX",
}


class ExtractedLineItem(StrictDecimalModel):
    """One line item parsed from unstructured invoice text."""

    sku: str | None = None
    description: str
    quantity: Decimal
    uom: str
    unit_price: Decimal
    line_total: Decimal | None = None

    @field_validator("uom", mode="before")
    @classmethod
    def normalize_uom(cls, value):
        if not isinstance(value, str):
            return value
        key = value.strip().lower()
        return UOM_ALIASES.get(key, value.strip().upper())

    @model_validator(mode="after")
    def validate_line_total(self):
        if self.line_total is not None:
            expected = (self.quantity * self.unit_price).quantize(
                Decimal("0.01"), rounding=ROUND_HALF_UP)
            if abs(expected - self.line_total) > Decimal("0.01"):
                raise ValueError(
                    f"line_total {self.line_total} does not match "
                    f"quantity * unit_price = {expected} (tolerance 0.01)")
        return self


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


class LlmInvoiceExtraction(StrictDecimalModel):
    """Fields the LLM provider returns. raw_text/extracted_at are set by the app."""

    invoice_number: str
    invoice_date: date
    vendor_name: str
    po_number: str
    line_items: list[ExtractedLineItem] = Field(min_length=1)
    surcharges: list[SurchargeItem] = Field(default_factory=list)


class SkuCatalogItem(StrictDecimalModel):
    """One entry in the SKU catalog passed to the parser prompt."""

    sku: str
    description: str
    case_conversion_factor: Decimal = Decimal("1")


class ParseRequest(BaseModel):
    raw_invoice_text: str
    po_number: str | None = None
    vendor_name: str | None = None
    sku_catalog: list[SkuCatalogItem] | None = None


class ParseResponse(BaseModel):
    status: str
    message: str
    parsed_invoice: ParsedInvoice | None = None
    fred_analysis: dict | None = None      # W2-3
    ai_resolution_brief: str | None = None  # W2-4
