package com.p2p.core.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BigDecimalMathServiceTest {

    private BigDecimalMathService math;

    @BeforeEach
    void setUp() {
        math = new BigDecimalMathService();
    }

    @Test
    @DisplayName("sqrt of perfect square 144 = 12")
    void sqrtPerfectSquare() {
        BigDecimal result = math.sqrt(new BigDecimal("144"));
        assertEquals(0, new BigDecimal("12").compareTo(result));
    }

    @Test
    @DisplayName("sqrt of 2 converges to 1.4142...")
    void sqrtTwo() {
        BigDecimal result = math.sqrt(BigDecimal.valueOf(2));
        assertEquals(0, new BigDecimal("1.4142135623730950").compareTo(result));
    }

    @Test
    @DisplayName("sqrt of zero = zero")
    void sqrtZero() {
        assertEquals(0, BigDecimal.ZERO.compareTo(math.sqrt(BigDecimal.ZERO)));
    }

    @Test
    @DisplayName("sqrt of negative number rejected")
    void sqrtNegativeRejected() {
        assertThrows(IllegalArgumentException.class, () -> math.sqrt(new BigDecimal("-1")));
    }
}
