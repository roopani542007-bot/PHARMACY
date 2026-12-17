package com.pharmacy.billing.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

import com.pharmacy.billing.entity.Sale;
import com.pharmacy.billing.entity.SaleType;

public interface SaleRepository extends JpaRepository<Sale, Long> {

    List<Sale> findByPharmacyIdOrderByIdDesc(Long pharmacyId);

    List<Sale> findByCustomerIdOrderByIdDesc(Long customerUserId);

    Optional<Sale> findByIdAndPharmacyId(Long id, Long pharmacyId);

    Optional<Sale> findByIdAndCustomerId(Long id, Long customerUserId);

    Optional<Sale> findByOrderId(Long orderId);

    // ---- Feature 19: walk-in (POS) sales ----

    List<Sale> findByPharmacyIdAndSaleTypeOrderByIdDesc(Long pharmacyId, SaleType saleType);

    List<Sale> findByWalkInCustomerIdOrderByIdDesc(Long walkInCustomerId);

    /** Locks the bill while a return is processed so two returns cannot both take the last unit. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Sale s where s.id = :id and s.pharmacy.id = :pid")
    Optional<Sale> findForUpdate(@Param("id") Long id, @Param("pid") Long pharmacyId);

    /** One row: [bills, billed total, refunds]. */
    @Query("select count(s), coalesce(sum(s.totalAmount), 0), coalesce(sum(s.refundTotal), 0) from Sale s "
         + "where s.pharmacy.id = :pid and s.saleType = :type and s.createdAt >= :from and s.createdAt < :to")
    List<Object[]> totals(@Param("pid") Long pharmacyId, @Param("type") SaleType type,
                          @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    /** Rows of [payment method, bills, billed total]. */
    @Query("select s.paymentMethod, count(s), coalesce(sum(s.totalAmount), 0) from Sale s "
         + "where s.pharmacy.id = :pid and s.saleType = :type and s.createdAt >= :from and s.createdAt < :to "
         + "group by s.paymentMethod order by sum(s.totalAmount) desc")
    List<Object[]> byPaymentMethod(@Param("pid") Long pharmacyId, @Param("type") SaleType type,
                                   @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    /** Rows of [pharmacist name, bills, billed total]. */
    @Query("select s.createdBy.fullName, count(s), coalesce(sum(s.totalAmount), 0) from Sale s "
         + "where s.pharmacy.id = :pid and s.saleType = :type and s.createdAt >= :from and s.createdAt < :to "
         + "group by s.createdBy.fullName order by sum(s.totalAmount) desc")
    List<Object[]> byCashier(@Param("pid") Long pharmacyId, @Param("type") SaleType type,
                             @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);
}
