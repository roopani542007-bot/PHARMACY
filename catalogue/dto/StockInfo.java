package com.pharmacy.catalogue.dto;

import java.math.BigDecimal;

/** Eligible units of one medicine and the price of the batch that will be sold first (FEFO). */
public class StockInfo {

    private final long units;
    private final BigDecimal unitPrice;

    public StockInfo(long units, BigDecimal unitPrice) {
        this.units = units;
        this.unitPrice = unitPrice;
    }

    public long getUnits() { return units; }

    /** Null when nothing is available. */
    public BigDecimal getUnitPrice() { return unitPrice; }

    public boolean isAvailable() { return units > 0; }
}
