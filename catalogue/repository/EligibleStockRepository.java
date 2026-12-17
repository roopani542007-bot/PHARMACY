package com.pharmacy.catalogue.repository;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.pharmacy.inventory.entity.Inventory;

import jakarta.persistence.LockModeType;

/**
 * Feature 7 (FEFO): finds only ELIGIBLE stock = has quantity, not expired,
 * medicine active. Always sorted by earliest expiry first.
 */
public interface EligibleStockRepository extends JpaRepository<Inventory, Long> {

    @Query("select i from Inventory i where i.pharmacy.id = :pid and i.quantity > 0 "
         + "and i.batch.expiryDate > :today and i.batch.medicine.active = true "
         + "order by i.batch.expiryDate asc, i.id asc")
    List<Inventory> findEligibleByPharmacy(@Param("pid") Long pharmacyId, @Param("today") LocalDate today);

    @Query("select i from Inventory i where i.pharmacy.id = :pid and i.batch.medicine.id = :mid "
         + "and i.quantity > 0 and i.batch.expiryDate > :today and i.batch.medicine.active = true "
         + "order by i.batch.expiryDate asc, i.id asc")
    List<Inventory> findEligibleForMedicine(@Param("pid") Long pharmacyId, @Param("mid") Long medicineId,
                                            @Param("today") LocalDate today);

    /** Same list, but the rows are LOCKED so two orders cannot take the same stock at once. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Inventory i where i.pharmacy.id = :pid and i.batch.medicine.id = :mid "
         + "and i.quantity > 0 and i.batch.expiryDate > :today and i.batch.medicine.active = true "
         + "order by i.batch.expiryDate asc, i.id asc")
    List<Inventory> findEligibleForUpdate(@Param("pid") Long pharmacyId, @Param("mid") Long medicineId,
                                          @Param("today") LocalDate today);

    /** Rows of [pharmacyId, units] for pharmacies that have the named medicine in eligible stock. */
    @Query("select i.pharmacy.id, sum(i.quantity) from Inventory i where i.quantity > 0 "
         + "and i.batch.expiryDate > :today and i.batch.medicine.active = true "
         + "and lower(i.batch.medicine.name) like lower(concat('%', :q, '%')) "
         + "group by i.pharmacy.id")
    List<Object[]> pharmaciesWithMedicine(@Param("q") String q, @Param("today") LocalDate today);
}
