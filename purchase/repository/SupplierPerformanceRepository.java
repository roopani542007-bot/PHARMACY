package com.pharmacy.purchase.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.pharmacy.purchase.entity.SupplierPerformance;

public interface SupplierPerformanceRepository extends JpaRepository<SupplierPerformance, Long> {

    List<SupplierPerformance> findByPharmacyId(Long pharmacyId);

    List<SupplierPerformance> findBySupplierIdOrderByIdDesc(Long supplierId);
}
