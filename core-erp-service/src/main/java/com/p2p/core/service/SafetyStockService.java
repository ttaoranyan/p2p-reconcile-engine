package com.p2p.core.service;

import com.p2p.core.model.SafetyStockResult;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Service
public class SafetyStockService {

    private static final int SCALE = 4;
    private static final BigDecimal Z_95 = new BigDecimal("1.65");

    private final BigDecimalMathService math;

    public SafetyStockService(BigDecimalMathService math) {
        this.math = math;
    }

    /**
     * Computes SS = Z * sqrt(Lbar * sigmaD^2 + Dbar^2 * sigmaL^2)
     * and ROP = Dbar * Lbar + SS.
     */
    public SafetyStockResult calculate(BigDecimal meanLeadTime, BigDecimal leadTimeStdDev,
                                       BigDecimal avgDailyDemand, BigDecimal demandStdDev) {
        validate(meanLeadTime, "Mean lead time");
        validate(leadTimeStdDev, "Lead time std dev");
        validate(avgDailyDemand, "Avg daily demand");
        validate(demandStdDev, "Demand std dev");

        BigDecimal demandVariance = demandStdDev.multiply(demandStdDev);
        BigDecimal leadTimeVariance = leadTimeStdDev.multiply(leadTimeStdDev);

        BigDecimal demandTerm = meanLeadTime.multiply(demandVariance);
        BigDecimal leadTimeTerm = avgDailyDemand.multiply(avgDailyDemand).multiply(leadTimeVariance);
        BigDecimal combinedVariance = demandTerm.add(leadTimeTerm);

        BigDecimal safetyStock = Z_95.multiply(math.sqrt(combinedVariance))
                .setScale(SCALE, RoundingMode.HALF_UP);

        BigDecimal reorderPoint = avgDailyDemand.multiply(meanLeadTime)
                .add(safetyStock)
                .setScale(SCALE, RoundingMode.HALF_UP);

        return SafetyStockResult.builder()
                .safetyStock(safetyStock)
                .reorderPoint(reorderPoint)
                .build();
    }

    private void validate(BigDecimal value, String label) {
        if (value == null || value.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException(label + " must be non-negative");
        }
    }
}
