package com.p2p.core.entity;

import jakarta.persistence.PrePersist;
import org.hibernate.annotations.JdbcTypeCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EntityLifecycleTest {

    @Test
    @DisplayName("All 5 entities have @PrePersist that sets createdAt when null")
    void prePersistSetsCreatedAt() throws Exception {
        List<Object> entities = List.of(
                Vendor.builder().name("V").build(),
                Material.builder().sku("S").caseConversionFactor(java.math.BigDecimal.ONE).build(),
                PurchaseOrder.builder().poNumber("PO").build(),
                GoodsReceipt.builder().build(),
                Invoice.builder().invoiceNumber("INV").build());

        for (Object entity : entities) {
            Method onCreate = findPrePersistMethod(entity.getClass());
            onCreate.setAccessible(true);
            onCreate.invoke(entity);
            assertNotNull(getField(entity, "createdAt"),
                    entity.getClass().getSimpleName() + " createdAt should be set by @PrePersist");
        }
    }

    @Test
    @DisplayName("@PrePersist does not overwrite an explicitly set createdAt")
    void prePersistPreservesExplicitValue() throws Exception {
        LocalDateTime fixed = LocalDateTime.of(2020, 1, 1, 0, 0);
        Vendor vendor = Vendor.builder().name("V").createdAt(fixed).build();
        Method onCreate = findPrePersistMethod(Vendor.class);
        onCreate.setAccessible(true);
        onCreate.invoke(vendor);
        assertTrue(fixed.equals(getField(vendor, "createdAt")));
    }

    @Test
    @DisplayName("Invoice.extractedJson is mapped with @JdbcTypeCode for JSONB")
    void extractedJsonHasJdbcTypeCode() throws Exception {
        Field field = Invoice.class.getDeclaredField("extractedJson");
        assertNotNull(field.getAnnotation(JdbcTypeCode.class),
                "extractedJson must use @JdbcTypeCode(SqlTypes.JSON) for PostgreSQL JSONB");
    }

    private Method findPrePersistMethod(Class<?> clazz) {
        for (Method m : clazz.getDeclaredMethods()) {
            if (m.isAnnotationPresent(PrePersist.class)) {
                return m;
            }
        }
        throw new AssertionError("No @PrePersist method found on " + clazz.getSimpleName());
    }

    private Object getField(Object entity, String name) throws Exception {
        Field field = entity.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(entity);
    }
}
