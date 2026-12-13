package com.p2p.core.service;

import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

/**
 * BigDecimal-only math helpers. No {@code double}/{@code float} anywhere —
 * AGENTS.md guardrail for strict financial precision.
 */
@Service
public class BigDecimalMathService {

    private static final int SCALE = 16;
    private static final MathContext MC = new MathContext(SCALE, RoundingMode.HALF_UP);

    /**
     * Square root via Newton's method (Heron's method), using only BigDecimal.
     * Converges quadratically; 30 iterations is far more than needed for NUMERIC(12,4) inputs.
     */
    public BigDecimal sqrt(BigDecimal value) {
        if (value == null || value.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("sqrt requires a non-negative value");
        }
        if (value.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO;
        }

        BigDecimal x = value.compareTo(BigDecimal.ONE) >= 0 ? value : BigDecimal.ONE;
        BigDecimal two = BigDecimal.valueOf(2);

        for (int i = 0; i < 30; i++) {
            BigDecimal next = x.add(value.divide(x, MC)).divide(two, MC);
            if (next.subtract(x).abs().compareTo(new BigDecimal("1e-15")) < 0) {
                return next;
            }
            x = next;
        }
        return x;
    }
}
