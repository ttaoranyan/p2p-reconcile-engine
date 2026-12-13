package com.p2p.core.service;

import com.p2p.core.model.SafetyStockResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SafetyStockServiceTest {

    private SafetyStockService service;

    @BeforeEach
    void setUp() {
        service = new SafetyStockService(new BigDecimalMathService());
    }

    @Test
    @DisplayName("Known formula: Lbar=4, sigmaL=1, Dbar=10, sigmaD=2")
    void knownFormula() {
        // demandTerm = 4 * (2^2) = 16; leadTimeTerm = 10^2 * 1^2 = 100
        // sqrt(116) = 10.7703...; SS = 1.65 * 10.7703 = 17.7710
        // ROP = 10 * 4 + 17.7710 = 57.7710
        SafetyStockResult r = service.calculate(
                new BigDecimal("4"), new BigDecimal("1"),
                new BigDecimal("10"), new BigDecimal("2"));

        assertEquals(new BigDecimal("17.7710"), r.getSafetyStock());
        assertEquals(new BigDecimal("57.7710"), r.getReorderPoint());
    }

    @Test
    @DisplayName("Zero lead-time variability: SS driven only by demand variance")
    void zeroLeadTimeVariability() {
        // demandTerm = 9 * (3^2) = 81; leadTimeTerm = 100 * 0 = 0
        // sqrt(81) = 9; SS = 1.65 * 9 = 14.8500; ROP = 10*9 + 14.85 = 104.8500
        SafetyStockResult r = service.calculate(
                new BigDecimal("9"), BigDecimal.ZERO,
                new BigDecimal("10"), new BigDecimal("3"));

        assertEquals(new BigDecimal("14.8500"), r.getSafetyStock());
        assertEquals(new BigDecimal("104.8500"), r.getReorderPoint());
    }

    @Test
    @DisplayName("Zero demand variability: SS driven only by lead-time variance")
    void zeroDemandVariability() {
        // demandTerm = 5 * 0 = 0; leadTimeTerm = 20^2 * 2^2 = 1600
        // sqrt(1600) = 40; SS = 1.65 * 40 = 66.0000; ROP = 20*5 + 66 = 166.0000
        SafetyStockResult r = service.calculate(
                new BigDecimal("5"), new BigDecimal("2"),
                new BigDecimal("20"), BigDecimal.ZERO);

        assertEquals(new BigDecimal("66.0000"), r.getSafetyStock());
        assertEquals(new BigDecimal("166.0000"), r.getReorderPoint());
    }

    @Test
    @DisplayName("All-zero variability → SS = 0, ROP = Dbar * Lbar")
    void zeroVariability() {
        SafetyStockResult r = service.calculate(
                new BigDecimal("7"), BigDecimal.ZERO,
                new BigDecimal("5"), BigDecimal.ZERO);

        assertEquals(new BigDecimal("0.0000"), r.getSafetyStock());
        assertEquals(new BigDecimal("35.0000"), r.getReorderPoint());
    }

    @Test
    @DisplayName("Higher lead-time std dev increases SS (dynamic recalc motivation)")
    void higherLeadTimeStdDevIncreasesSafetyStock() {
        SafetyStockResult stable = service.calculate(
                new BigDecimal("10"), new BigDecimal("1"),
                new BigDecimal("10"), new BigDecimal("2"));
        SafetyStockResult volatileSupplier = service.calculate(
                new BigDecimal("10"), new BigDecimal("5"),
                new BigDecimal("10"), new BigDecimal("2"));

        assert volatileSupplier.getSafetyStock().compareTo(stable.getSafetyStock()) > 0;
    }

    @Test
    @DisplayName("Negative input rejected")
    void negativeRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> service.calculate(new BigDecimal("-1"), BigDecimal.ONE,
                        BigDecimal.TEN, BigDecimal.ONE));
    }
}
