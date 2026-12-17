package com.pharmacy.inventory.dto;

/** Numbers shown on the pharmacist dashboard. All come from the database. */
public class DashboardStats {

    private final long activeMedicines;
    private final long totalUnits;
    private final long lowStock;
    private final long outOfStock;
    private final long expiringSoon;
    private final long expired;
    private final long criticalAtRisk;

    public DashboardStats(long activeMedicines, long totalUnits, long lowStock, long outOfStock,
                          long expiringSoon, long expired, long criticalAtRisk) {
        this.activeMedicines = activeMedicines;
        this.totalUnits = totalUnits;
        this.lowStock = lowStock;
        this.outOfStock = outOfStock;
        this.expiringSoon = expiringSoon;
        this.expired = expired;
        this.criticalAtRisk = criticalAtRisk;
    }

    public long getActiveMedicines() { return activeMedicines; }
    public long getTotalUnits() { return totalUnits; }
    public long getLowStock() { return lowStock; }
    public long getOutOfStock() { return outOfStock; }
    public long getExpiringSoon() { return expiringSoon; }
    public long getExpired() { return expired; }
    public long getCriticalAtRisk() { return criticalAtRisk; }
}
