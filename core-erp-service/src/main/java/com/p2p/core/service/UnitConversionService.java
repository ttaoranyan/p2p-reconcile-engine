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

    /**
     * Converts a quantity in a source UoM to the material's base UoM (EA).
     *
     * @param quantity          the quantity in the source unit
     * @param sourceUom         the unit the quantity is expressed in (EA, CASE, or BOX)
     * @param caseConversionFactor how many EA are in one CASE/BOX for this material
     * @return quantity normalized to base units (EA)
     */
    public BigDecimal toBaseUnits(BigDecimal quantity, String sourceUom, BigDecimal caseConversionFactor) {
        if (quantity == null) {
            throw new IllegalArgumentException("Quantity must not be null");
        }
        if (sourceUom == null || sourceUom.isBlank()) {
            throw new IllegalArgumentException("Source UoM must not be blank");
        }
        if (caseConversionFactor == null || caseConversionFactor.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Case conversion factor must be positive");
        }

        String normalizedUom = sourceUom.trim().toUpperCase(Locale.ROOT);

        return switch (normalizedUom) {
            case BASE_UOM -> quantity.setScale(SCALE, RoundingMode.HALF_UP);
            case CASE_UOM, BOX_UOM -> quantity
                    .multiply(caseConversionFactor)
                    .setScale(SCALE, RoundingMode.HALF_UP);
            default -> throw new IllegalArgumentException("Unsupported UoM: " + sourceUom);
        };
    }

    /**
     * Converts a per-CASE/BOX unit price to a per-EA unit price.
     * The inverse of quantity conversion: divide by the conversion factor.
     */
    public BigDecimal unitPriceToBaseUnits(BigDecimal unitPrice, String sourceUom, BigDecimal caseConversionFactor) {
        if (unitPrice == null) {
            throw new IllegalArgumentException("Unit price must not be null");
        }
        if (caseConversionFactor == null || caseConversionFactor.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Case conversion factor must be positive");
        }

        String normalizedUom = sourceUom == null ? "" : sourceUom.trim().toUpperCase(Locale.ROOT);

        return switch (normalizedUom) {
            case BASE_UOM -> unitPrice.setScale(SCALE, RoundingMode.HALF_UP);
            case CASE_UOM, BOX_UOM -> unitPrice
                    .divide(caseConversionFactor, SCALE, RoundingMode.HALF_UP);
            default -> throw new IllegalArgumentException("Unsupported UoM: " + sourceUom);
        };
    }
}
