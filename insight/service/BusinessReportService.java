package com.pharmacy.insight.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pharmacy.auth.entity.User;
import com.pharmacy.billing.entity.Sale;
import com.pharmacy.billing.entity.SaleItem;
import com.pharmacy.insight.repository.InsightRepository;
import com.pharmacy.inventory.dto.MedicineView;
import com.pharmacy.inventory.entity.Inventory;
import com.pharmacy.inventory.entity.StockMovement;
import com.pharmacy.inventory.repository.InventoryRepository;
import com.pharmacy.inventory.service.InventoryService;
import com.pharmacy.medicine.entity.Medicine;
import com.pharmacy.order.entity.CustomerOrder;
import com.pharmacy.order.entity.OrderStatus;
import com.pharmacy.purchase.entity.PurchaseOrder;
import com.pharmacy.purchase.entity.PurchasePaymentStatus;
import com.pharmacy.purchase.entity.PurchaseStatus;
import com.pharmacy.reconciliation.entity.DiscrepancyStatus;
import com.pharmacy.reconciliation.entity.StockDiscrepancy;

/**
 * Owner analytics: Sales Analytics, Purchase Reports, Inventory Reports, Customer Management
 * and the Financial Summary. All numbers are for ONE pharmacy and are added up here in Java.
 */
@Service
@Transactional(readOnly = true)
public class BusinessReportService {

    // ---------- shared ----------
    /** pct is the bar length (0 to 100) compared with the biggest value on the page. */
    public record Point(String label, BigDecimal amount, long count, int pct) { }

    public record LabelCount(String label, long count) { }

    // ---------- Sales ----------
    public record TopMedicine(String name, long units, BigDecimal revenue, int pct) { }

    public record SalesReport(int days, BigDecimal revenue, long bills, BigDecimal averageBill, long units,
                              boolean monthly, List<Point> series, List<TopMedicine> top,
                              List<LabelCount> orderStatuses, List<LabelCount> paymentMethods) { }

    // ---------- Purchases ----------
    public record SupplierRow(String supplier, long orders, BigDecimal value, BigDecimal paid, BigDecimal unpaid, int pct) { }

    public record PurchaseReport(int days, long orders, long received, BigDecimal receivedValue,
                                 BigDecimal paidInPeriod, BigDecimal unpaidTotal, long unpaidInvoices,
                                 List<SupplierRow> suppliers, List<Point> months, List<LabelCount> byStatus) { }

    // ---------- Inventory ----------
    public record CategoryValue(String category, long units, BigDecimal costValue, int pct) { }

    public record DeadStock(Medicine medicine, long units, BigDecimal costValue, LocalDate nearestExpiry) { }

    public record InventoryReport(BigDecimal costValue, BigDecimal retailValue, BigDecimal potentialMargin,
                                  long units, long medicines, long low, long out,
                                  BigDecimal expiredValue, BigDecimal expiring30Value,
                                  List<CategoryValue> categories, List<DeadStock> dead) { }

    // ---------- Customers ----------
    public record CustomerRow(User user, long orders, long delivered, BigDecimal spent, LocalDateTime lastOrder) { }

    public record CustomerReport(List<CustomerRow> rows, long customers, long repeatCustomers, BigDecimal totalSpent) { }

    // ---------- Finance ----------
    public record MonthRow(String month, BigDecimal revenue, BigDecimal cogs, BigDecimal grossProfit,
                           BigDecimal purchases, int pct) { }

    public record FinanceReport(int days, BigDecimal revenue, BigDecimal cogs, BigDecimal grossProfit,
                                BigDecimal marginPercent, BigDecimal purchasesReceived, BigDecimal paidToSuppliers,
                                BigDecimal payables, BigDecimal expiredWriteOffLoss, BigDecimal countAdjustmentLoss,
                                BigDecimal netResult, BigDecimal inventoryValue, List<MonthRow> months) { }

    // ---------- Dashboard ----------
    public record OwnerSummary(BigDecimal revenue30, long bills30, long orders30, long openOrders,
                               BigDecimal stockCost, long lowStock, long expiring30, long expired) { }

    private static final Set<OrderStatus> OPEN_ORDERS = EnumSet.of(OrderStatus.PLACED, OrderStatus.PRESCRIPTION_REVIEW,
            OrderStatus.CLARIFICATION_REQUESTED, OrderStatus.PRESCRIPTION_APPROVED, OrderStatus.CONFIRMED,
            OrderStatus.PACKED, OrderStatus.ASSIGNED_FOR_DELIVERY, OrderStatus.PICKED_UP, OrderStatus.OUT_FOR_DELIVERY);

    private final InsightRepository insightRepository;
    private final InventoryRepository inventoryRepository;
    private final InventoryService inventoryService;

    public BusinessReportService(InsightRepository insightRepository,
                                 InventoryRepository inventoryRepository,
                                 InventoryService inventoryService) {
        this.insightRepository = insightRepository;
        this.inventoryRepository = inventoryRepository;
        this.inventoryService = inventoryService;
    }

    /** Only these periods are allowed, so nobody can ask for an enormous query. */
    public static int safeDays(Integer days) {
        if (days == null) {
            return 30;
        }
        return (days == 7 || days == 30 || days == 90 || days == 365) ? days : 30;
    }

    // =====================================================================
    // Sales Analytics
    // =====================================================================
    public SalesReport sales(Long pharmacyId, int days) {
        LocalDate today = LocalDate.now();
        LocalDateTime from = today.minusDays(days - 1L).atStartOfDay();
        boolean monthly = days > 31;

        List<Sale> sales = insightRepository.salesSince(pharmacyId, from);
        BigDecimal revenue = BigDecimal.ZERO;
        Map<String, BigDecimal> amounts = new LinkedHashMap<>(); // keeps the days in date order
        Map<String, Long> counts = new HashMap<>();
        // start with every day (or month) at zero so the chart has no gaps
        for (LocalDate d = from.toLocalDate(); !d.isAfter(today); d = d.plusDays(1)) {
            String key = bucket(d, monthly);
            amounts.putIfAbsent(key, BigDecimal.ZERO);
        }
        for (Sale s : sales) {
            revenue = revenue.add(s.getNetAmount());
            String key = bucket(s.getCreatedAt().toLocalDate(), monthly);
            amounts.merge(key, s.getNetAmount(), BigDecimal::add);
            counts.merge(key, 1L, Long::sum);
        }
        List<Point> series = new ArrayList<>();
        BigDecimal max = amounts.values().stream().max(Comparator.naturalOrder()).orElse(BigDecimal.ZERO);
        for (Map.Entry<String, BigDecimal> e : amounts.entrySet()) {
            series.add(new Point(e.getKey(), e.getValue(), counts.getOrDefault(e.getKey(), 0L), pct(e.getValue(), max)));
        }

        Map<String, long[]> units = new HashMap<>();       // [units]
        Map<String, BigDecimal> money = new HashMap<>();
        long totalUnits = 0;
        for (SaleItem item : insightRepository.saleItemsSince(pharmacyId, from)) {
            String name = item.getMedicineName();
            units.computeIfAbsent(name, k -> new long[1])[0] += item.getNetQuantity();
            money.merge(name, item.getNetLineTotal(), BigDecimal::add);
            totalUnits += item.getNetQuantity();
        }
        List<TopMedicine> top = new ArrayList<>();
        BigDecimal topMax = money.values().stream().max(Comparator.naturalOrder()).orElse(BigDecimal.ZERO);
        for (Map.Entry<String, BigDecimal> e : money.entrySet()) {
            top.add(new TopMedicine(e.getKey(), units.get(e.getKey())[0], e.getValue(), pct(e.getValue(), topMax)));
        }
        top.sort(Comparator.comparing(TopMedicine::revenue).reversed());
        if (top.size() > 10) {
            top = new ArrayList<>(top.subList(0, 10));
        }

        Map<String, Long> statuses = new LinkedHashMap<>();
        Map<String, Long> payments = new LinkedHashMap<>();
        for (CustomerOrder o : insightRepository.ordersOfPharmacy(pharmacyId)) {
            if (o.getCreatedAt().isBefore(from)) {
                break; // newest first, so the rest are older
            }
            statuses.merge(o.getStatus().getLabel(), 1L, Long::sum);
            String method = (o.getPaymentMethod() == null || o.getPaymentMethod().isBlank()) ? "Not set" : o.getPaymentMethod();
            payments.merge(method, 1L, Long::sum);
        }

        BigDecimal avg = sales.isEmpty() ? BigDecimal.ZERO
                : revenue.divide(BigDecimal.valueOf(sales.size()), 2, RoundingMode.HALF_UP);
        return new SalesReport(days, revenue, sales.size(), avg, totalUnits, monthly, series, top,
                toList(statuses), toList(payments));
    }

    // =====================================================================
    // Purchase Reports
    // =====================================================================
    public PurchaseReport purchases(Long pharmacyId, int days) {
        LocalDate today = LocalDate.now();
        LocalDateTime from = today.minusDays(days - 1L).atStartOfDay();
        List<PurchaseOrder> orders = insightRepository.purchasesSince(pharmacyId, from);

        long received = 0;
        BigDecimal receivedValue = BigDecimal.ZERO;
        BigDecimal paidInPeriod = BigDecimal.ZERO;
        Map<String, Long> statuses = new LinkedHashMap<>();
        Map<String, long[]> supplierOrders = new LinkedHashMap<>();
        Map<String, BigDecimal> supplierValue = new HashMap<>();
        Map<String, BigDecimal> supplierPaid = new HashMap<>();
        Map<String, BigDecimal> supplierUnpaid = new HashMap<>();
        Map<String, BigDecimal> monthValue = new TreeMap<>();

        for (PurchaseOrder po : orders) {
            statuses.merge(po.getStatus().getLabel(), 1L, Long::sum);
            if (po.getStatus() == PurchaseStatus.DRAFT || po.getStatus() == PurchaseStatus.CANCELLED
                    || po.getStatus() == PurchaseStatus.DECLINED) {
                continue; // these never became a real purchase
            }
            BigDecimal value = valueOf(po);
            String supplier = po.getSupplier().getCompanyName();
            supplierOrders.computeIfAbsent(supplier, k -> new long[1])[0]++;
            supplierValue.merge(supplier, value, BigDecimal::add);
            if (po.getPaymentStatus() == PurchasePaymentStatus.PAID) {
                supplierPaid.merge(supplier, value, BigDecimal::add);
                paidInPeriod = paidInPeriod.add(value);
            } else if (po.getInvoiceAmount() != null) {
                supplierUnpaid.merge(supplier, po.getInvoiceAmount(), BigDecimal::add);
            }
            if (po.getStatus() == PurchaseStatus.RECEIVED) {
                received++;
                receivedValue = receivedValue.add(value);
            }
            monthValue.merge(po.getCreatedAt().format(DateTimeFormatter.ofPattern("yyyy-MM")), value, BigDecimal::add);
        }

        BigDecimal max = supplierValue.values().stream().max(Comparator.naturalOrder()).orElse(BigDecimal.ZERO);
        List<SupplierRow> rows = new ArrayList<>();
        for (Map.Entry<String, BigDecimal> e : supplierValue.entrySet()) {
            rows.add(new SupplierRow(e.getKey(), supplierOrders.get(e.getKey())[0], e.getValue(),
                    supplierPaid.getOrDefault(e.getKey(), BigDecimal.ZERO),
                    supplierUnpaid.getOrDefault(e.getKey(), BigDecimal.ZERO), pct(e.getValue(), max)));
        }
        rows.sort(Comparator.comparing(SupplierRow::value).reversed());

        BigDecimal monthMax = monthValue.values().stream().max(Comparator.naturalOrder()).orElse(BigDecimal.ZERO);
        List<Point> months = new ArrayList<>();
        for (Map.Entry<String, BigDecimal> e : monthValue.entrySet()) {
            months.add(new Point(e.getKey(), e.getValue(), 0, pct(e.getValue(), monthMax)));
        }

        List<PurchaseOrder> unpaid = insightRepository.unpaidInvoices(pharmacyId);
        BigDecimal unpaidTotal = BigDecimal.ZERO;
        for (PurchaseOrder po : unpaid) {
            unpaidTotal = unpaidTotal.add(po.getInvoiceAmount());
        }
        return new PurchaseReport(days, orders.size(), received, receivedValue, paidInPeriod,
                unpaidTotal, unpaid.size(), rows, months, toList(statuses));
    }

    private BigDecimal valueOf(PurchaseOrder po) {
        if (po.getInvoiceAmount() != null) {
            return po.getInvoiceAmount();
        }
        return po.getQuoteTotal() == null ? BigDecimal.ZERO : po.getQuoteTotal();
    }

    // =====================================================================
    // Inventory Reports
    // =====================================================================
    public InventoryReport inventory(Long pharmacyId) {
        LocalDate today = LocalDate.now();
        BigDecimal cost = BigDecimal.ZERO;
        BigDecimal retail = BigDecimal.ZERO;
        BigDecimal expiredValue = BigDecimal.ZERO;
        BigDecimal expiring = BigDecimal.ZERO;
        long units = 0;
        Map<String, long[]> catUnits = new LinkedHashMap<>();
        Map<String, BigDecimal> catValue = new HashMap<>();
        Map<Long, long[]> perMedicineUnits = new LinkedHashMap<>();
        Map<Long, BigDecimal> perMedicineValue = new HashMap<>();
        Map<Long, Medicine> medicines = new HashMap<>();
        Map<Long, LocalDate> nearest = new HashMap<>();

        for (Inventory inv : inventoryRepository.findStocked(pharmacyId)) {
            BigDecimal q = BigDecimal.valueOf(inv.getQuantity());
            BigDecimal c = inv.getBatch().getPurchasePrice().multiply(q);
            cost = cost.add(c);
            retail = retail.add(inv.getBatch().getSellingPrice().multiply(q));
            units += inv.getQuantity();
            long days = ChronoUnit.DAYS.between(today, inv.getBatch().getExpiryDate());
            if (days < 0) {
                expiredValue = expiredValue.add(c);
            } else if (days <= 30) {
                expiring = expiring.add(c);
            }
            Medicine m = inv.getBatch().getMedicine();
            String cat = m.getCategory() == null ? "Uncategorised" : m.getCategory().getName();
            catUnits.computeIfAbsent(cat, k -> new long[1])[0] += inv.getQuantity();
            catValue.merge(cat, c, BigDecimal::add);
            perMedicineUnits.computeIfAbsent(m.getId(), k -> new long[1])[0] += inv.getQuantity();
            perMedicineValue.merge(m.getId(), c, BigDecimal::add);
            medicines.put(m.getId(), m);
            nearest.putIfAbsent(m.getId(), inv.getBatch().getExpiryDate()); // rows are sorted by expiry
        }

        BigDecimal max = catValue.values().stream().max(Comparator.naturalOrder()).orElse(BigDecimal.ZERO);
        List<CategoryValue> categories = new ArrayList<>();
        for (Map.Entry<String, BigDecimal> e : catValue.entrySet()) {
            categories.add(new CategoryValue(e.getKey(), catUnits.get(e.getKey())[0], e.getValue(), pct(e.getValue(), max)));
        }
        categories.sort(Comparator.comparing(CategoryValue::costValue).reversed());

        // Dead stock: stock on the shelf, but nothing sold in the last 90 days
        Set<Long> sold = new HashSet<>();
        for (SaleItem item : insightRepository.saleItemsSince(pharmacyId, today.minusDays(90).atStartOfDay())) {
            if (item.getMedicine() != null) {
                sold.add(item.getMedicine().getId());
            }
        }
        List<DeadStock> dead = new ArrayList<>();
        for (Map.Entry<Long, long[]> e : perMedicineUnits.entrySet()) {
            if (!sold.contains(e.getKey())) {
                dead.add(new DeadStock(medicines.get(e.getKey()), e.getValue()[0],
                        perMedicineValue.get(e.getKey()), nearest.get(e.getKey())));
            }
        }
        dead.sort(Comparator.comparing(DeadStock::costValue).reversed());
        if (dead.size() > 15) {
            dead = new ArrayList<>(dead.subList(0, 15));
        }

        long low = 0;
        long out = 0;
        long active = 0;
        for (MedicineView v : inventoryService.medicinesWithStock(pharmacyId, null)) {
            if (!v.getMedicine().isActive()) {
                continue;
            }
            active++;
            if ("OUT".equals(v.getStatus())) {
                out++;
            } else if ("LOW".equals(v.getStatus())) {
                low++;
            }
        }
        return new InventoryReport(cost, retail, retail.subtract(cost), units, active, low, out,
                expiredValue, expiring, categories, dead);
    }

    // =====================================================================
    // Customer Management
    // =====================================================================
    public CustomerReport customers(Long pharmacyId, String search) {
        String q = (search == null) ? "" : search.trim().toLowerCase();
        Map<Long, User> users = new LinkedHashMap<>();
        Map<Long, long[]> counts = new HashMap<>();   // [orders, delivered]
        Map<Long, BigDecimal> spent = new HashMap<>();
        Map<Long, LocalDateTime> last = new HashMap<>();

        for (CustomerOrder o : insightRepository.ordersOfPharmacy(pharmacyId)) { // newest first
            User u = o.getCustomer();
            users.putIfAbsent(u.getId(), u);
            long[] c = counts.computeIfAbsent(u.getId(), k -> new long[2]);
            c[0]++;
            if (o.getStatus() == OrderStatus.DELIVERED) {
                c[1]++;
                if (o.getFinalTotal() != null) {
                    spent.merge(u.getId(), o.getFinalTotal(), BigDecimal::add);
                }
            }
            last.putIfAbsent(u.getId(), o.getCreatedAt());
        }

        List<CustomerRow> rows = new ArrayList<>();
        long repeat = 0;
        BigDecimal total = BigDecimal.ZERO;
        for (User u : users.values()) {
            long[] c = counts.get(u.getId());
            BigDecimal s = spent.getOrDefault(u.getId(), BigDecimal.ZERO);
            if (c[0] > 1) {
                repeat++;
            }
            total = total.add(s);
            boolean matches = q.isEmpty()
                    || u.getFullName().toLowerCase().contains(q)
                    || u.getEmail().toLowerCase().contains(q)
                    || (u.getPhone() != null && u.getPhone().contains(q));
            if (matches) {
                rows.add(new CustomerRow(u, c[0], c[1], s, last.get(u.getId())));
            }
        }
        rows.sort(Comparator.comparing(CustomerRow::spent).reversed());
        return new CustomerReport(rows, users.size(), repeat, total);
    }

    // =====================================================================
    // Financial Summary
    // =====================================================================
    public FinanceReport finance(Long pharmacyId, int days) {
        LocalDate today = LocalDate.now();
        LocalDateTime from = today.minusDays(days - 1L).atStartOfDay();
        LocalDateTime fetchFrom = today.minusDays(Math.max(days, 190)).atStartOfDay();

        Map<String, BigDecimal> mRevenue = new TreeMap<>();
        Map<String, BigDecimal> mCogs = new HashMap<>();
        Map<String, BigDecimal> mPurchases = new HashMap<>();
        for (int i = 5; i >= 0; i--) {
            mRevenue.put(today.minusMonths(i).format(DateTimeFormatter.ofPattern("yyyy-MM")), BigDecimal.ZERO);
        }
        DateTimeFormatter monthFmt = DateTimeFormatter.ofPattern("yyyy-MM");

        BigDecimal revenue = BigDecimal.ZERO;
        for (Sale s : insightRepository.salesSince(pharmacyId, fetchFrom)) {
            String m = s.getCreatedAt().format(monthFmt);
            if (mRevenue.containsKey(m)) {
                mRevenue.merge(m, s.getNetAmount(), BigDecimal::add);
            }
            if (!s.getCreatedAt().isBefore(from)) {
                revenue = revenue.add(s.getNetAmount());
            }
        }
        BigDecimal cogs = BigDecimal.ZERO;
        for (SaleItem item : insightRepository.saleItemsSince(pharmacyId, fetchFrom)) {
            BigDecimal c = item.getBatch().getPurchasePrice().multiply(BigDecimal.valueOf(item.getNetQuantity()));
            String m = item.getSale().getCreatedAt().format(monthFmt);
            if (mRevenue.containsKey(m)) {
                mCogs.merge(m, c, BigDecimal::add);
            }
            if (!item.getSale().getCreatedAt().isBefore(from)) {
                cogs = cogs.add(c);
            }
        }

        BigDecimal purchasesReceived = BigDecimal.ZERO;
        BigDecimal paid = BigDecimal.ZERO;
        for (PurchaseOrder po : insightRepository.purchasesSince(pharmacyId, fetchFrom)) {
            if (po.getStatus() == PurchaseStatus.RECEIVED && po.getReceivedAt() != null) {
                String m = po.getReceivedAt().format(monthFmt);
                if (mRevenue.containsKey(m)) {
                    mPurchases.merge(m, valueOf(po), BigDecimal::add);
                }
                if (!po.getReceivedAt().isBefore(from)) {
                    purchasesReceived = purchasesReceived.add(valueOf(po));
                }
            }
            if (po.getPaymentStatus() == PurchasePaymentStatus.PAID && po.getPaidAt() != null
                    && !po.getPaidAt().isBefore(from)) {
                paid = paid.add(valueOf(po));
            }
        }
        BigDecimal payables = BigDecimal.ZERO;
        for (PurchaseOrder po : insightRepository.unpaidInvoices(pharmacyId)) {
            payables = payables.add(po.getInvoiceAmount());
        }

        BigDecimal writeOff = BigDecimal.ZERO;
        for (StockMovement mv : insightRepository.movementsSince(pharmacyId, from)) {
            if (mv.getReason() != null && mv.getReason().startsWith(ExpiryService.WRITE_OFF_REASON)) {
                writeOff = writeOff.add(mv.getBatch().getPurchasePrice()
                        .multiply(BigDecimal.valueOf(-(long) mv.getQuantityChange())));
            }
        }
        BigDecimal adjustment = BigDecimal.ZERO;
        for (StockDiscrepancy d : insightRepository.discrepanciesWithStatus(pharmacyId, DiscrepancyStatus.APPROVED)) {
            if (d.getDecidedAt() != null && !d.getDecidedAt().isBefore(from)) {
                // a shortage (negative difference) is a loss, a surplus is a gain
                adjustment = adjustment.add(d.getUnitCost().multiply(BigDecimal.valueOf(-(long) d.getDifference())));
            }
        }

        BigDecimal gross = revenue.subtract(cogs);
        BigDecimal margin = revenue.signum() == 0 ? BigDecimal.ZERO
                : gross.multiply(BigDecimal.valueOf(100)).divide(revenue, 1, RoundingMode.HALF_UP);
        BigDecimal net = gross.subtract(writeOff).subtract(adjustment);

        BigDecimal stockValue = BigDecimal.ZERO;
        for (Inventory inv : inventoryRepository.findStocked(pharmacyId)) {
            stockValue = stockValue.add(inv.getBatch().getPurchasePrice().multiply(BigDecimal.valueOf(inv.getQuantity())));
        }

        BigDecimal max = mRevenue.values().stream().max(Comparator.naturalOrder()).orElse(BigDecimal.ZERO);
        List<MonthRow> months = new ArrayList<>();
        for (Map.Entry<String, BigDecimal> e : mRevenue.entrySet()) {
            BigDecimal c = mCogs.getOrDefault(e.getKey(), BigDecimal.ZERO);
            months.add(new MonthRow(e.getKey(), e.getValue(), c, e.getValue().subtract(c),
                    mPurchases.getOrDefault(e.getKey(), BigDecimal.ZERO), pct(e.getValue(), max)));
        }
        return new FinanceReport(days, revenue, cogs, gross, margin, purchasesReceived, paid, payables,
                writeOff, adjustment, net, stockValue, months);
    }

    // =====================================================================
    // Owner dashboard summary
    // =====================================================================
    public OwnerSummary summary(Long pharmacyId) {
        LocalDateTime from = LocalDate.now().minusDays(29).atStartOfDay();
        BigDecimal revenue = BigDecimal.ZERO;
        long bills = 0;
        for (Sale s : insightRepository.salesSince(pharmacyId, from)) {
            revenue = revenue.add(s.getNetAmount());
            bills++;
        }
        long orders30 = 0;
        long open = 0;
        for (CustomerOrder o : insightRepository.ordersOfPharmacy(pharmacyId)) {
            if (OPEN_ORDERS.contains(o.getStatus())) {
                open++;
            }
            if (!o.getCreatedAt().isBefore(from)) {
                orders30++;
            }
        }
        BigDecimal stock = BigDecimal.ZERO;
        for (Inventory inv : inventoryRepository.findStocked(pharmacyId)) {
            stock = stock.add(inv.getBatch().getPurchasePrice().multiply(BigDecimal.valueOf(inv.getQuantity())));
        }
        var stats = inventoryService.stats(pharmacyId);
        return new OwnerSummary(revenue, bills, orders30, open, stock,
                stats.getLowStock() + stats.getOutOfStock(), stats.getExpiringSoon(), stats.getExpired());
    }

    // ---------- helpers ----------
    private String bucket(LocalDate d, boolean monthly) {
        return d.format(DateTimeFormatter.ofPattern(monthly ? "yyyy-MM" : "dd MMM"));
    }

    private int pct(BigDecimal value, BigDecimal max) {
        if (max == null || max.signum() <= 0 || value == null || value.signum() <= 0) {
            return 0;
        }
        return Math.min(100, value.multiply(BigDecimal.valueOf(100)).divide(max, 0, RoundingMode.HALF_UP).intValue());
    }

    private List<LabelCount> toList(Map<String, Long> map) {
        List<LabelCount> list = new ArrayList<>();
        for (Map.Entry<String, Long> e : map.entrySet()) {
            list.add(new LabelCount(e.getKey(), e.getValue()));
        }
        return list;
    }
}
