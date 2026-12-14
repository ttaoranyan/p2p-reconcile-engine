"""SKU catalog and deterministic description -> SKU mapping.

Default catalog mirrors the 15 materials seeded in schema.sql/seed.sql.
Callers can override it via ParseRequest.sku_catalog for custom spreadsheets.
"""

from decimal import Decimal
from difflib import get_close_matches

from schemas import SkuCatalogItem

DEFAULT_SKU_CATALOG: list[SkuCatalogItem] = [
    SkuCatalogItem(sku="MAT-DIESEL-001", description="No. 2 Diesel Fuel (litres)", case_conversion_factor=Decimal("1.0000")),
    SkuCatalogItem(sku="MAT-IT-LAP-002", description="Dell Latitude 5540 Laptop", case_conversion_factor=Decimal("1.0000")),
    SkuCatalogItem(sku="MAT-IT-SW-003", description="Cisco Catalyst 2960 Switch", case_conversion_factor=Decimal("1.0000")),
    SkuCatalogItem(sku="MAT-OFF-PAP-004", description="Copy Paper A4 500-sheet (reams)", case_conversion_factor=Decimal("10.0000")),
    SkuCatalogItem(sku="MAT-OFF-TON-005", description="HP LaserJet Toner Cartridge", case_conversion_factor=Decimal("8.0000")),
    SkuCatalogItem(sku="MAT-SEC-CAM-006", description="Axis P3245 Network Camera", case_conversion_factor=Decimal("1.0000")),
    SkuCatalogItem(sku="MAT-CON-LMB-007", description="2x4 Lumber 8ft (pieces)", case_conversion_factor=Decimal("20.0000")),
    SkuCatalogItem(sku="MAT-CON-HAT-008", description="Hard Hat CSA Approved", case_conversion_factor=Decimal("20.0000")),
    SkuCatalogItem(sku="MAT-TRN-CRT-009", description="Artwork Shipping Crate (large)", case_conversion_factor=Decimal("4.0000")),
    SkuCatalogItem(sku="MAT-TRN-STP-010", description="Palette Wrapping Film (rolls)", case_conversion_factor=Decimal("6.0000")),
    SkuCatalogItem(sku="MAT-ART-CNV-011", description="Canvas Panel 24x36", case_conversion_factor=Decimal("6.0000")),
    SkuCatalogItem(sku="MAT-ART-FRM-012", description="Aluminum Frame 24x36", case_conversion_factor=Decimal("6.0000")),
    SkuCatalogItem(sku="MAT-BOU-GFT-013", description="Canadian Souvenir Gift Set", case_conversion_factor=Decimal("12.0000")),
    SkuCatalogItem(sku="MAT-CLN-WIP-014", description="Disinfectant Wipes (boxes)", case_conversion_factor=Decimal("12.0000")),
    SkuCatalogItem(sku="MAT-ELE-CBL-015", description="Cat6 Ethernet Cable 305m roll", case_conversion_factor=Decimal("10.0000")),
]

# Deterministic aliases for common invoice abbreviations (lowercase substring match).
SKU_ALIASES: dict[str, str] = {
    "diesel": "MAT-DIESEL-001",
    "latitude 5540": "MAT-IT-LAP-002",
    "laptop": "MAT-IT-LAP-002",
    "catalyst 2960": "MAT-IT-SW-003",
    "switch": "MAT-IT-SW-003",
    "copy paper": "MAT-OFF-PAP-004",
    "paper a4": "MAT-OFF-PAP-004",
    "laserjet toner": "MAT-OFF-TON-005",
    "toner": "MAT-OFF-TON-005",
    "axis p3245": "MAT-SEC-CAM-006",
    "network camera": "MAT-SEC-CAM-006",
    "lumber": "MAT-CON-LMB-007",
    "hard hat": "MAT-CON-HAT-008",
    "shipping crate": "MAT-TRN-CRT-009",
    "wrapping film": "MAT-TRN-STP-010",
    "canvas panel": "MAT-ART-CNV-011",
    "aluminum frame": "MAT-ART-FRM-012",
    "souvenir gift": "MAT-BOU-GFT-013",
    "disinfectant wipes": "MAT-CLN-WIP-014",
    "cat6": "MAT-ELE-CBL-015",
    "ethernet cable": "MAT-ELE-CBL-015",
}

_FUZZY_CUTOFF = 0.6


def resolve_catalog(catalog: list[SkuCatalogItem] | None) -> list[SkuCatalogItem]:
    return catalog if catalog else DEFAULT_SKU_CATALOG


def map_description_to_sku(description: str, catalog: list[SkuCatalogItem] | None = None) -> str | None:
    """Map a free-text line description to a SKU using aliases then difflib fuzzy fallback."""
    items = resolve_catalog(catalog)
    text = description.strip().lower()
    if not text:
        return None

    for alias, sku in SKU_ALIASES.items():
        if alias in text and any(item.sku == sku for item in items):
            return sku

    matches = get_close_matches(
        description.strip(), [item.description for item in items], n=1, cutoff=_FUZZY_CUTOFF)
    if matches:
        return next(item.sku for item in items if item.description == matches[0])
    return None


def catalog_as_prompt_lines(catalog: list[SkuCatalogItem] | None = None) -> str:
    items = resolve_catalog(catalog)
    return "\n".join(
        f"- {item.sku}: {item.description} (1 CASE/BOX = {item.case_conversion_factor} EA)"
        for item in items
    )
