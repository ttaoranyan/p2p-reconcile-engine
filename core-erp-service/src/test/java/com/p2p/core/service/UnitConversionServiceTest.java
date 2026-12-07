package com.p2p.core.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class UnitConversionServiceTest {

    private UnitConversionService service;

    @BeforeEach
    void setUp() {
        service = new UnitConversionService();
    }

    @Test
    @DisplayName("EA quantity passes through unchanged with scale 4")
    void eaQuantityPassesThrough() {
        BigDecimal result = service.toBaseUnits(new BigDecimal("100"), "EA", new BigDecimal("10"));
        assertEquals(new BigDecimal("100.0000"), result);
    }

    @Test
    @DisplayName("CASE quantity multiplies by conversion factor")
    void caseQuantityMultiplies() {
        BigDecimal result = service.toBaseUnits(new BigDecimal("12"), "CASE", new BigDecimal("10"));
        assertEquals(new BigDecimal("120.0000"), result);
    }

    @Test
    @DisplayName("BOX quantity multiplies by conversion factor")
    void boxQuantityMultiplies() {
        BigDecimal result = service.toBaseUnits(new BigDecimal("5"), "BOX", new BigDecimal("12"));
        assertEquals(new BigDecimal("60.0000"), result);
    }

    @ParameterizedTest
    @ValueSource(strings = {"case", "Case", " CASE "})
    @DisplayName("UoM matching is case-insensitive and trims whitespace")
    void uomIsCaseInsensitive(String uom) {
        BigDecimal result = service.toBaseUnits(new BigDecimal("3"), uom, new BigDecimal("10"));
        assertEquals(new BigDecimal("30.0000"), result);
    }

    @Test
    @DisplayName("Fractional case quantity converts correctly")
    void fractionalCaseQuantity() {
        BigDecimal result = service.toBaseUnits(new BigDecimal("1.5"), "CASE", new BigDecimal("12"));
        assertEquals(new BigDecimal("18.0000"), result);
    }

    @Test
    @DisplayName("CASE price divides by conversion factor to get per-EA price")
    void casePriceDivides() {
        BigDecimal result = service.unitPriceToBaseUnits(new BigDecimal("45.00"), "CASE", new BigDecimal("10"));
        assertEquals(new BigDecimal("4.5000"), result);
    }

    @Test
    @DisplayName("EA price passes through unchanged")
    void eaPricePassesThrough() {
        BigDecimal result = service.unitPriceToBaseUnits(new BigDecimal("1.85"), "EA", new BigDecimal("10"));
        assertEquals(new BigDecimal("1.8500"), result);
    }

    @Test
    @DisplayName("Non-terminating division rounds HALF_UP to scale 4")
    void priceDivisionRoundsHalfUp() {
        BigDecimal result = service.unitPriceToBaseUnits(new BigDecimal("10"), "CASE", new BigDecimal("3"));
        assertEquals(new BigDecimal("3.3333"), result);
    }

    @Test
    @DisplayName("Null quantity is rejected")
    void nullQuantityRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> service.toBaseUnits(null, "EA", BigDecimal.TEN));
    }

    @Test
    @DisplayName("Blank UoM is rejected")
    void blankUomRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> service.toBaseUnits(BigDecimal.ONE, "  ", BigDecimal.TEN));
    }

    @Test
    @DisplayName("Zero conversion factor is rejected")
    void zeroFactorRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> service.toBaseUnits(BigDecimal.ONE, "CASE", BigDecimal.ZERO));
    }

    @Test
    @DisplayName("Unsupported UoM is rejected")
    void unsupportedUomRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> service.toBaseUnits(BigDecimal.ONE, "PALLET", BigDecimal.TEN));
    }
}
