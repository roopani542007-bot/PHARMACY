package com.pharmacy.purchase.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.pharmacy.purchase.entity.PurchaseOrder;
import com.pharmacy.purchase.entity.PurchaseStatus;

public interface PurchaseOrderRepository extends JpaRepository<PurchaseOrder, Long> {

    List<PurchaseOrder> findByPharmacyIdOrderByIdDesc(Long pharmacyId);

    Optional<PurchaseOrder> findByIdAndPharmacyId(Long id, Long pharmacyId);

    Optional<PurchaseOrder> findByIdAndSupplierId(Long id, Long supplierId);

    List<PurchaseOrder> findBySupplierIdAndStatusInOrderByIdDesc(Long supplierId, Collection<PurchaseStatus> statuses);

    long countBySupplierIdAndStatus(Long supplierId, PurchaseStatus status);
}
