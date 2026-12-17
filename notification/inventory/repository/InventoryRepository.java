package com.pharmacy.inventory.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.pharmacy.inventory.entity.Inventory;

public interface InventoryRepository extends JpaRepository<Inventory, Long> {

    Optional<Inventory> findByBranchIdAndBatchId(Long branchId, Long batchId);

    /** Batches that have stock, earliest expiry first. */
    @Query("select i from Inventory i where i.pharmacy.id = :pid and i.quantity > 0 "
         + "order by i.batch.expiryDate asc, i.batch.medicine.name asc")
    List<Inventory> findStocked(@Param("pid") Long pharmacyId);

    @Query("select i from Inventory i where i.pharmacy.id = :pid and i.quantity > 0 and "
         + "(lower(i.batch.medicine.name) like lower(concat('%', :q, '%')) "
         + " or lower(i.batch.batchNumber) like lower(concat('%', :q, '%'))) "
         + "order by i.batch.expiryDate asc, i.batch.medicine.name asc")
    List<Inventory> searchStocked(@Param("pid") Long pharmacyId, @Param("q") String q);

    @Query("select i from Inventory i where i.pharmacy.id = :pid and i.batch.medicine.id = :mid "
         + "order by i.batch.expiryDate asc")
    List<Inventory> findByMedicine(@Param("pid") Long pharmacyId, @Param("mid") Long medicineId);

    /** Rows of [medicineId, totalQuantity]. */
    @Query("select i.batch.medicine.id, sum(i.quantity) from Inventory i "
         + "where i.pharmacy.id = :pid group by i.batch.medicine.id")
    List<Object[]> totalsByMedicine(@Param("pid") Long pharmacyId);

    @Query("select coalesce(sum(i.quantity), 0) from Inventory i where i.pharmacy.id = :pid")
    Long totalUnits(@Param("pid") Long pharmacyId);

    @Query("select count(i) from Inventory i where i.pharmacy.id = :pid and i.quantity > 0 "
         + "and i.batch.expiryDate < :today")
    Long countExpired(@Param("pid") Long pharmacyId, @Param("today") LocalDate today);

    @Query("select count(i) from Inventory i where i.pharmacy.id = :pid and i.quantity > 0 "
         + "and i.batch.expiryDate between :from and :to")
    Long countExpiringBetween(@Param("pid") Long pharmacyId,
                              @Param("from") LocalDate from, @Param("to") LocalDate to);
}
