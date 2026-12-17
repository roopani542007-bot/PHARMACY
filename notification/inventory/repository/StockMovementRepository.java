package com.pharmacy.inventory.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.pharmacy.inventory.entity.MovementType;
import com.pharmacy.inventory.entity.StockMovement;

public interface StockMovementRepository extends JpaRepository<StockMovement, Long> {

    Page<StockMovement> findByPharmacyId(Long pharmacyId, Pageable pageable);

    Page<StockMovement> findByPharmacyIdAndMovementType(Long pharmacyId, MovementType type, Pageable pageable);
}
