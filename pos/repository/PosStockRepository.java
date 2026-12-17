package com.pharmacy.pos.repository;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.pharmacy.inventory.entity.Inventory;

/** Counter search: only sellable stock (quantity > 0, not expired, medicine active), earliest expiry first. */
public interface PosStockRepository extends Repository<Inventory, Long> {

    @Query("select i from Inventory i where i.pharmacy.id = :pid and i.quantity > 0 "
         + "and i.batch.expiryDate > :today and i.batch.medicine.active = true and "
         + "(lower(i.batch.medicine.name) like lower(concat('%', :q, '%')) "
         + " or lower(i.batch.medicine.genericName) like lower(concat('%', :q, '%')) "
         + " or i.batch.medicine.barcode = :q) "
         + "order by i.batch.medicine.name asc, i.batch.expiryDate asc, i.id asc")
    List<Inventory> search(@Param("pid") Long pharmacyId, @Param("q") String q,
                           @Param("today") LocalDate today, Pageable pageable);
}
