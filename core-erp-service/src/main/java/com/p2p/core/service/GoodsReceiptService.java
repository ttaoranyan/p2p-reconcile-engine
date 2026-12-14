package com.p2p.core.service;

import com.p2p.core.entity.GoodsReceipt;
import com.p2p.core.entity.Material;
import com.p2p.core.entity.PurchaseOrder;
import com.p2p.core.entity.Vendor;
import com.p2p.core.model.GoodsReceiptResponse;
import com.p2p.core.model.SafetyStockResult;
import com.p2p.core.repository.GoodsReceiptRepository;
import com.p2p.core.repository.MaterialRepository;
import com.p2p.core.repository.PurchaseOrderRepository;
import com.p2p.core.repository.VendorRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Service
public class GoodsReceiptService {

    private static final int SCALE = 4;

    private final GoodsReceiptRepository grRepository;
    private final PurchaseOrderRepository poRepository;
    private final MaterialRepository materialRepository;
    private final VendorRepository vendorRepository;
    private final SafetyStockService safetyStockService;
    private final BigDecimalMathService math;
    private final UnitConversionService conversionService;

    public GoodsReceiptService(GoodsReceiptRepository grRepository,
                               PurchaseOrderRepository poRepository,
                               MaterialRepository materialRepository,
                               VendorRepository vendorRepository,
                               SafetyStockService safetyStockService,
                               BigDecimalMathService math,
                               UnitConversionService conversionService) {
        this.grRepository = grRepository;
        this.poRepository = poRepository;
        this.materialRepository = materialRepository;
        this.vendorRepository = vendorRepository;
        this.safetyStockService = safetyStockService;
        this.math = math;
        this.conversionService = conversionService;
    }

    @Transactional
    public GoodsReceiptResponse logReceipt(GoodsReceipt receipt) {
        PurchaseOrder po = receipt.getPurchaseOrder();
        if (po == null || po.getVendor() == null) {
            throw new IllegalArgumentException("Goods receipt must reference a PO with a vendor");
        }

        GoodsReceipt saved = grRepository.save(receipt);
        Vendor vendor = po.getVendor();

        incrementMaterialStock(po, receipt);
        updateVendorLeadTimeStats(vendor);
        Vendor savedVendor = vendorRepository.save(vendor);

        List<GoodsReceiptResponse.MaterialPolicyUpdate> updates =
                recalculateMaterialsForVendor(savedVendor);

        return GoodsReceiptResponse.builder()
                .goodsReceiptId(saved.getId())
                .vendorName(savedVendor.getName())
                .leadTimeMeanDays(savedVendor.getLeadTimeMeanDays())
                .leadTimeStdDevDays(savedVendor.getLeadTimeStdDevDays())
                .materialUpdates(updates)
                .build();
    }

    private void incrementMaterialStock(PurchaseOrder po, GoodsReceipt receipt) {
        Material material = po.getMaterial();
        if (material == null || receipt.getReceivedQty() == null) {
            return;
        }
        BigDecimal factor = material.getCaseConversionFactor();
        BigDecimal receivedBase = conversionService.toBaseUnits(
                receipt.getReceivedQty(), receipt.getReceivedUom(), factor);
        BigDecimal current = material.getCurrentStock() == null
                ? BigDecimal.ZERO.setScale(SCALE)
                : material.getCurrentStock();
        material.setCurrentStock(current.add(receivedBase).setScale(SCALE, RoundingMode.HALF_UP));
        materialRepository.save(material);
    }

    private void updateVendorLeadTimeStats(Vendor vendor) {
        List<BigDecimal> observations = grRepository.findByVendor(vendor).stream()
                .map(GoodsReceipt::getActualLeadTimeDays)
                .filter(Objects::nonNull)
                .toList();

        if (observations.isEmpty()) {
            return;
        }

        BigDecimal n = BigDecimal.valueOf(observations.size());
        BigDecimal sum = observations.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal mean = sum.divide(n, SCALE, RoundingMode.HALF_UP);

        BigDecimal divisor = observations.size() >= 2
                ? BigDecimal.valueOf(observations.size() - 1L)
                : BigDecimal.ONE;
        BigDecimal variance = observations.stream()
                .map(x -> x.subtract(mean).pow(2))
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .divide(divisor, SCALE, RoundingMode.HALF_UP);
        BigDecimal stdDev = math.sqrt(variance).setScale(SCALE, RoundingMode.HALF_UP);

        vendor.setLeadTimeMeanDays(mean);
        vendor.setLeadTimeStdDevDays(stdDev);
    }

    private List<GoodsReceiptResponse.MaterialPolicyUpdate> recalculateMaterialsForVendor(Vendor vendor) {
        List<Material> materials = poRepository.findDistinctMaterialsByVendor(vendor);
        List<GoodsReceiptResponse.MaterialPolicyUpdate> updates = new ArrayList<>();

        for (Material material : materials) {
            if (material.getAvgDailyDemand() == null || material.getDemandStdDev() == null) {
                continue;
            }

            SafetyStockResult result = safetyStockService.calculate(
                    vendor.getLeadTimeMeanDays(),
                    vendor.getLeadTimeStdDevDays(),
                    material.getAvgDailyDemand(),
                    material.getDemandStdDev());

            material.setSafetyStock(result.getSafetyStock());
            material.setReorderPoint(result.getReorderPoint());

            boolean reorderAlert = material.getCurrentStock() != null
                    && material.getCurrentStock().compareTo(result.getReorderPoint()) <= 0;
            material.setReorderAlert(reorderAlert);

            materialRepository.save(material);

            updates.add(GoodsReceiptResponse.MaterialPolicyUpdate.builder()
                    .sku(material.getSku())
                    .safetyStock(result.getSafetyStock())
                    .reorderPoint(result.getReorderPoint())
                    .currentStock(material.getCurrentStock())
                    .reorderAlert(reorderAlert)
                    .build());
        }
        return updates;
    }
}
