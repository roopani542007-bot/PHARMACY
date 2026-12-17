package com.pharmacy.purchase.dto;

import com.pharmacy.supplier.entity.Supplier;

/** Feature 5: the supplier reliability summary of one pharmacy's dealings with one supplier. */
public class SupplierSummary {

    private final Supplier supplier;
    private final int orders;
    private final long onTimePercent;
    private final long fillPercent;
    private final long damagePercent;
    private final long shortUnits;
    private final long damagedUnits;
    private final long lateOrders;
    private final int score;
    private final String rating;
    private final String confidence;

    public SupplierSummary(Supplier supplier, int orders, long onTimePercent, long fillPercent,
                           long damagePercent, long shortUnits, long damagedUnits, long lateOrders,
                           int score, String rating, String confidence) {
        this.supplier = supplier;
        this.orders = orders;
        this.onTimePercent = onTimePercent;
        this.fillPercent = fillPercent;
        this.damagePercent = damagePercent;
        this.shortUnits = shortUnits;
        this.damagedUnits = damagedUnits;
        this.lateOrders = lateOrders;
        this.score = score;
        this.rating = rating;
        this.confidence = confidence;
    }

    public Supplier getSupplier() { return supplier; }
    public int getOrders() { return orders; }
    public long getOnTimePercent() { return onTimePercent; }
    public long getFillPercent() { return fillPercent; }
    public long getDamagePercent() { return damagePercent; }
    public long getShortUnits() { return shortUnits; }
    public long getDamagedUnits() { return damagedUnits; }
    public long getLateOrders() { return lateOrders; }
    public int getScore() { return score; }
    public String getRating() { return rating; }
    public String getConfidence() { return confidence; }
    public boolean isHasHistory() { return orders > 0; }
}
