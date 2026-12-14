from decimal import Decimal

from schemas import SkuCatalogItem
from sku_catalog import (
    DEFAULT_SKU_CATALOG,
    catalog_as_prompt_lines,
    map_description_to_sku,
    resolve_catalog,
)


def test_default_catalog_has_15_seeded_materials():
    assert len(DEFAULT_SKU_CATALOG) == 15
    assert DEFAULT_SKU_CATALOG[0].sku == "MAT-DIESEL-001"
    assert DEFAULT_SKU_CATALOG[3].case_conversion_factor == Decimal("10.0000")


def test_alias_mapping_exact():
    assert map_description_to_sku("No. 2 Diesel Fuel (litres)") == "MAT-DIESEL-001"
    assert map_description_to_sku("copy paper A4") == "MAT-OFF-PAP-004"
    assert map_description_to_sku("Dell Latitude 5540") == "MAT-IT-LAP-002"


def test_fuzzy_fallback():
    # "Dell Latitiude 5540" has a typo, so aliases miss; difflib should still match.
    assert map_description_to_sku("Dell Latitiude 5540 Lapto") == "MAT-IT-LAP-002"


def test_unknown_description_returns_none():
    assert map_description_to_sku("Unidentifiable widget") is None


def test_custom_catalog_override():
    custom = [SkuCatalogItem(sku="MAT-CUSTOM", description="Custom Widget", case_conversion_factor=Decimal("2"))]
    assert map_description_to_sku("Custom Widget", custom) == "MAT-CUSTOM"
    assert map_description_to_sku("Diesel", custom) is None
    assert resolve_catalog(custom) == custom


def test_prompt_lines_include_catalog():
    prompt = catalog_as_prompt_lines()
    assert "MAT-DIESEL-001" in prompt
    assert "1 CASE/BOX = 10.0000 EA" in prompt
