package com.pharmacy.purchase.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.pharmacy.purchase.entity.PurchaseOrderItem;
import com.pharmacy.purchase.entity.PurchaseStatus;

public interface PurchaseOrderItemRepository extends JpaRepository<PurchaseOrderItem, Long> {

    List<PurchaseOrderItem> findByPurchaseOrderIdOrderByIdAsc(Long purchaseOrderId);

    Optional<PurchaseOrderItem> findByPurchaseOrderIdAndMedicineId(Long purchaseOrderId, Long medicineId);

    Optional<PurchaseOrderItem> findByIdAndPurchaseOrderId(Long id, Long purchaseOrderId);

    /** Rows of [medicineName, totalRequested] for the supplier's open requests ("medicine requirements"). */
    @Query("select i.medicineName, sum(i.quantityRequested) from PurchaseOrderItem i "
         + "where i.purchaseOrder.supplier.id = :sid and i.purchaseOrder.status = :status "
         + "group by i.medicineName order by i.medicineName")
    List<Object[]> requirements(@Param("sid") Long supplierId, @Param("status") PurchaseStatus status);
}
