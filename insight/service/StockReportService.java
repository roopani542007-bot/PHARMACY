package com.pharmacy.insight.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pharmacy.insight.repository.InsightRepository;
import com.pharmacy.inventory.entity.Inventory;
import com.pharmacy.inventory.entity.MovementType;
import com.pharmacy.inventory.entity.StockMovement;
import com.pharmacy.inventory.repository.InventoryRepository;
import com.pharmacy.inventory.repository.StockMovementRepository;
import com.pharmacy.medicine.entity.Medicine;
import com.pharmacy.medicine.repository.MedicineRepository;
import com.pharmacy.pharmacy.entity.PharmacyBranch;
import com.pharmacy.pharmacy.repository.PharmacyBranchRepository;

/**
 * Read-only stock views for large pharmacies: Stock Reports (staff), FEFO Management (staff)
 * and Stock Monitoring (owner).
 */
@Service
@Transactional(readOnly = true)
public class StockReportService {

    // ---------- Stock Reports ----------
    public record StockSummaryRow(Medicine medicine, long units, int batches, BigDecimal costValue,
                                  BigDecimal retailValue, LocalDate nearestExpiry, String status) { }

    public record MovementSummary(MovementType type, long count, long unitsIn, long unitsOut) { }

    public record StockReport(List<StockSummaryRow> rows, long totalUnits, BigDecimal costValue,
                              BigDecimal retailValue, List<MovementSummary> movements, int movementDays) { }

    // ---------- FEFO ----------
    /** state: EXPIRED (must not be sold), NEXT (sold first), URGENT (next and under 30 days) or QUEUED. */
    public record FefoRow(Inventory inventory, int position, long daysLeft, String state) { }

    public record FefoGroup(Medicine medicine, long sellableUnits, List<FefoRow> batches) { }

    // ---------- Stock Monitoring ----------
    public record BranchSummary(PharmacyBranch branch, long units, int batches, BigDecimal costValue,
                                long lowItems, long expiringSoon, long expiredBatches) { }

    public record LowStockAlert(String branchName, Medicine medicine, long units) { }

    public record Monitoring(List<BranchSummary> branches, List<LowStockAlert> alerts, List<StockMovement> recent,
                             long totalUnits, BigDecimal totalCost) { }

    private final InventoryRepository inventoryRepository;
    private final MedicineRepository medicineRepository;
    private final StockMovementRepository movementRepository;
    private final InsightRepository insightRepository;
    private final PharmacyBranchRepository branchRepository;

    public StockReportService(InventoryRepository inventoryRepository,
                              MedicineRepository medicineRepository,
                              StockMovementRepository movementRepository,
                              InsightRepository insightRepository,
                              PharmacyBranchRepository branchRepository) {
        this.inventoryRepository = inventoryRepository;
        this.medicineRepository = medicineRepository;
        this.movementRepository = movementRepository;
        this.insightRepository = insightRepository;
        this.branchRepository = branchRepository;
    }

    public StockReport stockReport(Long pharmacyId, int movementDays) {
        Map<Long, List<Inventory>> byMedicine = new LinkedHashMap<>();
        for (Inventory inv : inventoryRepository.findStocked(pharmacyId)) {
            byMedicine.computeIfAbsent(inv.getBatch().getMedicine().getId(), k -> new ArrayList<>()).add(inv);
        }

        List<StockSummaryRow> rows = new ArrayList<>();
        long totalUnits = 0;
        BigDecimal cost = BigDecimal.ZERO;
        BigDecimal retail = BigDecimal.ZERO;
        for (Medicine m : medicineRepository.findByPharmacyIdAndActiveTrueOrderByNameAsc(pharmacyId)) {
            List<Inventory> batches = byMedicine.getOrDefault(m.getId(), List.of());
            long units = 0;
            BigDecimal c = BigDecimal.ZERO;
            BigDecimal r = BigDecimal.ZERO;
            LocalDate nearest = null;
            for (Inventory inv : batches) { // sorted: earliest expiry first
                units += inv.getQuantity();
                BigDecimal q = BigDecimal.valueOf(inv.getQuantity());
                c = c.add(inv.getBatch().getPurchasePrice().multiply(q));
                r = r.add(inv.getBatch().getSellingPrice().multiply(q));
                if (nearest == null) {
                    nearest = inv.getBatch().getExpiryDate();
                }
            }
            String status = units <= 0 ? "OUT" : (units <= m.getReorderLevel() ? "LOW" : "OK");
            rows.add(new StockSummaryRow(m, units, batches.size(), c, r, nearest, status));
            totalUnits += units;
            cost = cost.add(c);
            retail = retail.add(r);
        }

        Map<MovementType, long[]> sums = new EnumMap<>(MovementType.class);
        LocalDateTime from = LocalDate.now().minusDays(movementDays).atStartOfDay();
        for (StockMovement mv : insightRepository.movementsSince(pharmacyId, from)) {
            long[] s = sums.computeIfAbsent(mv.getMovementType(), k -> new long[3]);
            s[0]++;
            if (mv.getQuantityChange() > 0) {
                s[1] += mv.getQuantityChange();
            } else {
                s[2] += -mv.getQuantityChange();
            }
        }
        List<MovementSummary> movements = new ArrayList<>();
        for (MovementType type : MovementType.values()) {
            long[] s = sums.get(type);
            movements.add(new MovementSummary(type, s == null ? 0 : s[0], s == null ? 0 : s[1], s == null ? 0 : s[2]));
        }
        return new StockReport(rows, totalUnits, cost, retail, movements, movementDays);
    }

    /** Rows of the stock report as CSV text (opens in Excel). */
    public String stockReportCsv(Long pharmacyId) {
        StringBuilder sb = new StringBuilder();
        sb.append("Medicine,Strength,Form,Units in stock,Batches,Nearest expiry,Cost value,Retail value,Status\n");
        for (StockSummaryRow r : stockReport(pharmacyId, 30).rows()) {
            sb.append(csv(r.medicine().getName())).append(',')
              .append(csv(r.medicine().getStrength())).append(',')
              .append(csv(r.medicine().getDosageForm())).append(',')
              .append(r.units()).append(',')
              .append(r.batches()).append(',')
              .append(r.nearestExpiry() == null ? "" : r.nearestExpiry().toString()).append(',')
              .append(r.costValue().setScale(2, java.math.RoundingMode.HALF_UP)).append(',')
              .append(r.retailValue().setScale(2, java.math.RoundingMode.HALF_UP)).append(',')
              .append(r.status()).append('\n');
        }
        return sb.toString();
    }

    private String csv(String v) {
        if (v == null) {
            return "";
        }
        String s = v.replace("\"", "\"\"");
        // stop spreadsheet formula injection from typed text
        if (!s.isEmpty() && "=+-@".indexOf(s.charAt(0)) >= 0) {
            s = "'" + s;
        }
        return "\"" + s + "\"";
    }

    /** FEFO queue: for each medicine, the batches in the order they must be sold. */
    public List<FefoGroup> fefoQueue(Long pharmacyId) {
        LocalDate today = LocalDate.now();
        Map<Long, List<Inventory>> byMedicine = new LinkedHashMap<>();
        for (Inventory inv : inventoryRepository.findStocked(pharmacyId)) {
            byMedicine.computeIfAbsent(inv.getBatch().getMedicine().getId(), k -> new ArrayList<>()).add(inv);
        }
        List<FefoGroup> groups = new ArrayList<>();
        for (List<Inventory> batches : byMedicine.values()) {
            List<FefoRow> rows = new ArrayList<>();
            long sellable = 0;
            int position = 0;
            boolean nextAssigned = false;
            for (Inventory inv : batches) { // earliest expiry first
                long days = ChronoUnit.DAYS.between(today, inv.getBatch().getExpiryDate());
                String state;
                if (days < 0) {
                    state = "EXPIRED";
                    rows.add(new FefoRow(inv, 0, days, state));
                    continue;
                }
                position++;
                sellable += inv.getQuantity();
                if (!nextAssigned) {
                    state = days <= 30 ? "URGENT" : "NEXT";
                    nextAssigned = true;
                } else {
                    state = "QUEUED";
                }
                rows.add(new FefoRow(inv, position, days, state));
            }
            groups.add(new FefoGroup(batches.get(0).getBatch().getMedicine(), sellable, rows));
        }
        // medicines with something urgent or expired first
        groups.sort((a, b) -> Integer.compare(urgency(b), urgency(a)));
        return groups;
    }

    private int urgency(FefoGroup g) {
        int best = 0;
        for (FefoRow r : g.batches()) {
            if ("EXPIRED".equals(r.state())) {
                best = Math.max(best, 2);
            } else if ("URGENT".equals(r.state())) {
                best = Math.max(best, 1);
            }
        }
        return best;
    }

    /** Branch-by-branch stock position for the owner of a large pharmacy. */
    public Monitoring monitoring(Long pharmacyId) {
        LocalDate today = LocalDate.now();
        List<Inventory> all = inventoryRepository.findStocked(pharmacyId);

        List<BranchSummary> summaries = new ArrayList<>();
        List<LowStockAlert> alerts = new ArrayList<>();
        long totalUnits = 0;
        BigDecimal totalCost = BigDecimal.ZERO;

        for (PharmacyBranch branch : branchRepository.findByPharmacyIdOrderByMainDescNameAsc(pharmacyId)) {
            long units = 0;
            int batches = 0;
            long expiring = 0;
            long expired = 0;
            BigDecimal cost = BigDecimal.ZERO;
            Map<Long, Long> perMedicine = new LinkedHashMap<>();
            Map<Long, Medicine> medicines = new LinkedHashMap<>();

            for (Inventory inv : all) {
                if (!inv.getBranch().getId().equals(branch.getId())) {
                    continue;
                }
                units += inv.getQuantity();
                batches++;
                cost = cost.add(inv.getBatch().getPurchasePrice().multiply(BigDecimal.valueOf(inv.getQuantity())));
                long days = ChronoUnit.DAYS.between(today, inv.getBatch().getExpiryDate());
                if (days < 0) {
                    expired++;
                } else if (days <= 30) {
                    expiring++;
                }
                Medicine m = inv.getBatch().getMedicine();
                perMedicine.merge(m.getId(), (long) inv.getQuantity(), Long::sum);
                medicines.put(m.getId(), m);
            }

            long low = 0;
            for (Map.Entry<Long, Long> e : perMedicine.entrySet()) {
                Medicine m = medicines.get(e.getKey());
                if (e.getValue() <= m.getReorderLevel()) {
                    low++;
                    if (alerts.size() < 40) {
                        alerts.add(new LowStockAlert(branch.getName(), m, e.getValue()));
                    }
                }
            }
            summaries.add(new BranchSummary(branch, units, batches, cost, low, expiring, expired));
            totalUnits += units;
            totalCost = totalCost.add(cost);
        }

        List<StockMovement> recent = movementRepository
                .findByPharmacyId(pharmacyId, PageRequest.of(0, 15, Sort.by(Sort.Direction.DESC, "id")))
                .getContent();
        return new Monitoring(summaries, alerts, recent, totalUnits, totalCost);
    }
}
