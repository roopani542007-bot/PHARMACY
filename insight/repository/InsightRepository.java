package com.pharmacy.insight.repository;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.pharmacy.billing.entity.Sale;
import com.pharmacy.billing.entity.SaleItem;
import com.pharmacy.inventory.entity.StockMovement;
import com.pharmacy.order.entity.CustomerOrder;
import com.pharmacy.purchase.entity.PurchaseOrder;
import com.pharmacy.reconciliation.entity.DiscrepancyStatus;
import com.pharmacy.reconciliation.entity.StockDiscrepancy;

/**
 * Read-only queries used by the Expiry, FEFO, Demand Prediction, Reports and Owner Analytics pages.
 * Every query is limited to ONE pharmacy. The numbers are added up in Java (see the services),
 * which keeps the queries simple and database independent.
 */
public interface InsightRepository extends Repository<Sale, Long> {

    @Query("select s from Sale s where s.pharmacy.id = :pid and s.createdAt >= :from order by s.createdAt asc")
    List<Sale> salesSince(@Param("pid") Long pharmacyId, @Param("from") LocalDateTime from);

    @Query("select si from SaleItem si where si.sale.pharmacy.id = :pid and si.sale.createdAt >= :from")
    List<SaleItem> saleItemsSince(@Param("pid") Long pharmacyId, @Param("from") LocalDateTime from);

    @Query("select po from PurchaseOrder po where po.pharmacy.id = :pid and po.createdAt >= :from order by po.createdAt asc")
    List<PurchaseOrder> purchasesSince(@Param("pid") Long pharmacyId, @Param("from") LocalDateTime from);

    /** Every purchase order that has an invoice but is not paid yet (all time). */
    @Query("select po from PurchaseOrder po where po.pharmacy.id = :pid and po.invoiceAmount is not null "
         + "and po.paymentStatus = com.pharmacy.purchase.entity.PurchasePaymentStatus.UNPAID order by po.id desc")
    List<PurchaseOrder> unpaidInvoices(@Param("pid") Long pharmacyId);

    @Query("select o from CustomerOrder o where o.pharmacy.id = :pid order by o.createdAt desc")
    List<CustomerOrder> ordersOfPharmacy(@Param("pid") Long pharmacyId);

    @Query("select m from StockMovement m where m.pharmacy.id = :pid and m.createdAt >= :from order by m.id desc")
    List<StockMovement> movementsSince(@Param("pid") Long pharmacyId, @Param("from") LocalDateTime from);

    @Query("select d from StockDiscrepancy d where d.pharmacy.id = :pid and d.status = :status")
    List<StockDiscrepancy> discrepanciesWithStatus(@Param("pid") Long pharmacyId,
                                                   @Param("status") DiscrepancyStatus status);
}
