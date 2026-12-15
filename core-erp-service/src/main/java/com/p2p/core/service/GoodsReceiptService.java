package com.p2p.core.service;

import com.p2p.core.entity.GoodsReceipt;
import com.p2p.core.entity.Material;
import com.p2p.core.entity.PurchaseOrder;
import com.p2p.core.entity.Vendor;
import com.p2p.core.model.GoodsReceiptRequest;
import com.p2p.core.model.GoodsReceiptResponse;
import com.p2p.core.model.SafetyStockResult;
import com.p2p.core.repository.GoodsReceiptRepository;
import com.p2p.core.repository.MaterialRepository;
import com.p2p.core.repository.PurchaseOrderRepository;
import com.p2p.core.repository.VendorRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Service
public class GoodsReceiptService {

    private static final int SCALE = 4;
    private static final BigDecimal HOURS_PER_DAY = BigDecimal.valueOf(86_400_000L);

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
    public GoodsReceiptResponse logReceipt(GoodsReceiptRequest request) {
        if (request.getReceiptNumber() != null && !request.getReceiptNumber().isBlank()) {
            Optional<GoodsReceipt> existing = grRepository.findByReceiptNumber(request.getReceiptNumber());
            if (existing.isPresent()) {
                return buildResponse(existing.get());
            }
        }

        PurchaseOrder po = poRepository.findLockedByPoNumber(request.getPoNumber())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "PO not found: " + request.getPoNumber()));

        if (request.getReceiptNumber() != null && !request.getReceiptNumber().isBlank()) {
            Optional<GoodsReceipt> raced = grRepository.findByReceiptNumber(request.getReceiptNumber());
            if (raced.isPresent()) {
                return buildResponse(raced.get());
            }
        }

        Long materialId = po.getMaterial() == null ? null : po.getMaterial().getId();
        Long vendorId = po.getVendor() == null ? null : po.getVendor().getId();
        if (materialId == null || vendorId == null) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "PO must reference a material and vendor");
        }

        // Reattach managed, locked instances so lazy associations stay usable.
        Material material = materialRepository.findLockedById(materialId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Material not found"));
        Vendor vendor = vendorRepository.findLockedById(vendorId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Vendor not found"));

        BigDecimal actualLeadTime = resolveLeadTime(request, po);

        GoodsReceipt receipt = GoodsReceipt.builder()
                .purchaseOrder(po)
                .receiptNumber(blankToNull(request.getReceiptNumber()))
                .receivedQty(request.getReceivedQty())
                .receivedUom(request.getReceivedUom())
                .receiptDate(request.getReceiptDate())
                .actualLeadTimeDays(actualLeadTime)
                .build();

        GoodsReceipt saved = grRepository.save(receipt);

        incrementMaterialStock(material, receipt);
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

    private GoodsReceiptResponse buildResponse(GoodsReceipt receipt) {
        PurchaseOrder po = receipt.getPurchaseOrder();
        Vendor vendor = po == null ? null : po.getVendor();
        List<GoodsReceiptResponse.MaterialPolicyUpdate> updates = vendor == null
                ? List.of()
                : readMaterialPolicies(vendor);
        return GoodsReceiptResponse.builder()
                .goodsReceiptId(receipt.getId())
                .vendorName(vendor == null ? null : vendor.getName())
                .leadTimeMeanDays(vendor == null ? null : vendor.getLeadTimeMeanDays())
                .leadTimeStdDevDays(vendor == null ? null : vendor.getLeadTimeStdDevDays())
                .materialUpdates(updates)
                .build();
    }

    private List<GoodsReceiptResponse.MaterialPolicyUpdate> readMaterialPolicies(Vendor vendor) {
        List<GoodsReceiptResponse.MaterialPolicyUpdate> updates = new ArrayList<>();
        for (Material material : poRepository.findDistinctMaterialsByVendor(vendor)) {
            updates.add(toPolicyUpdate(material));
        }
        return updates;
    }

    private GoodsReceiptResponse.MaterialPolicyUpdate toPolicyUpdate(Material material) {
        boolean reorderAlert = Boolean.TRUE.equals(material.getReorderAlert());
        return GoodsReceiptResponse.MaterialPolicyUpdate.builder()
                .sku(material.getSku())
                .safetyStock(material.getSafetyStock())
                .reorderPoint(material.getReorderPoint())
                .currentStock(material.getCurrentStock())
                .reorderAlert(reorderAlert)
                .build();
    }

    private BigDecimal resolveLeadTime(GoodsReceiptRequest request, PurchaseOrder po) {
        if (request.getActualLeadTimeDays() != null) {
            return request.getActualLeadTimeDays();
        }
        if (po.getOrderDate() == null || request.getReceiptDate() == null) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "actualLeadTimeDays is required when PO orderDate or receiptDate is missing");
        }
        long millis = Duration.between(po.getOrderDate(), request.getReceiptDate()).toMillis();
        if (millis < 0) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "receiptDate must not precede PO orderDate");
        }
        return BigDecimal.valueOf(millis)
                .divide(HOURS_PER_DAY, SCALE, RoundingMode.HALF_UP);
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    private void incrementMaterialStock(Material material, GoodsReceipt receipt) {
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
        if (vendor.getLeadTimeMeanDays() == null || vendor.getLeadTimeStdDevDays() == null) {
            return List.of();
        }
        // Lock all vendor materials in ascending id order to avoid deadlocks between
        // concurrent receipts for different POs from the same vendor.
        List<Long> materialIds = poRepository.findMaterialIdsByVendorIdOrderById(vendor.getId());
        List<Material> materials = new ArrayList<>();
        for (Long id : materialIds) {
            materialRepository.findLockedById(id).ifPresent(materials::add);
        }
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

            GoodsReceiptResponse.MaterialPolicyUpdate update = toPolicyUpdate(material);
            updates.add(GoodsReceiptResponse.MaterialPolicyUpdate.builder()
                    .sku(update.getSku())
                    .safetyStock(result.getSafetyStock())
                    .reorderPoint(result.getReorderPoint())
                    .currentStock(update.getCurrentStock())
                    .reorderAlert(update.isReorderAlert())
                    .build());
        }
        return updates;
    }
}
