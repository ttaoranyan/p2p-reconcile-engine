package com.p2p.core.service;

import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

@Service
public class UnitConversionService {

    public static final String BASE_UOM = "EA";
    public static final String CASE_UOM = "CASE";
    public static final String BOX_UOM = "BOX";

    private static final int SCALE = 4;
    public static final int EXACT_SCALE = 16;

    /**
     * Converts a quantity in a source UoM to the material's base UoM (EA), scale 4.
     */
    public BigDecimal toBaseUnits(BigDecimal quantity, String sourceUom, BigDecimal caseConversionFactor) {
        return toBaseUnits(quantity, sourceUom, caseConversionFactor, SCALE);
    }

    /**
     * Converts with high intermediate precision for exact tolerance comparisons.
     */
    public BigDecimal toBaseUnitsExact(BigDecimal quantity, String sourceUom, BigDecimal caseConversionFactor) {
        return toBaseUnits(quantity, sourceUom, caseConversionFactor, EXACT_SCALE);
    }

    private BigDecimal toBaseUnits(BigDecimal quantity, String sourceUom, BigDecimal caseConversionFactor, int scale) {
        validate(quantity, sourceUom, caseConversionFactor);
        String normalizedUom = sourceUom.trim().toUpperCase(Locale.ROOT);
        return switch (normalizedUom) {
            case BASE_UOM -> quantity.setScale(scale, RoundingMode.HALF_UP);
            case CASE_UOM, BOX_UOM -> quantity.multiply(caseConversionFactor).setScale(scale, RoundingMode.HALF_UP);
            default -> throw new IllegalArgumentException("Unsupported UoM: " + sourceUom);
        };
    }

    /**
     * Converts a per-CASE/BOX unit price to a per-EA unit price, scale 4.
     */
    public BigDecimal unitPriceToBaseUnits(BigDecimal unitPrice, String sourceUom, BigDecimal caseConversionFactor) {
        return unitPriceToBaseUnits(unitPrice, sourceUom, caseConversionFactor, SCALE);
    }

    /**
     * Converts a per-CASE/BOX unit price with high intermediate precision.
     */
    public BigDecimal unitPriceToBaseUnitsExact(BigDecimal unitPrice, String sourceUom, BigDecimal caseConversionFactor) {
        return unitPriceToBaseUnits(unitPrice, sourceUom, caseConversionFactor, EXACT_SCALE);
    }

    private BigDecimal unitPriceToBaseUnits(BigDecimal unitPrice, String sourceUom,
                                            BigDecimal caseConversionFactor, int scale) {
        if (unitPrice == null) {
            throw new IllegalArgumentException("Unit price must not be null");
        }
        if (caseConversionFactor == null || caseConversionFactor.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Case conversion factor must be positive");
        }
        String normalizedUom = sourceUom == null ? "" : sourceUom.trim().toUpperCase(Locale.ROOT);
        return switch (normalizedUom) {
            case BASE_UOM -> unitPrice.setScale(scale, RoundingMode.HALF_UP);
            case CASE_UOM, BOX_UOM -> unitPrice.divide(caseConversionFactor, scale, RoundingMode.HALF_UP);
            default -> throw new IllegalArgumentException("Unsupported UoM: " + sourceUom);
        };
    }

    private void validate(BigDecimal quantity, String sourceUom, BigDecimal factor) {
        if (quantity == null) {
            throw new IllegalArgumentException("Quantity must not be null");
        }
        if (sourceUom == null || sourceUom.isBlank()) {
            throw new IllegalArgumentException("Source UoM must not be blank");
        }
        if (factor == null || factor.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Case conversion factor must be positive");
        }
    }
}
