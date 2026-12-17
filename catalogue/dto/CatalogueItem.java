package com.pharmacy.catalogue.dto;

import java.math.BigDecimal;

import com.pharmacy.medicine.entity.Medicine;

/** One medicine in the customer catalogue. Shows no supplier or purchase information. */
public class CatalogueItem {

    private final Medicine medicine;
    private final long units;
    private final BigDecimal unitPrice;

    public CatalogueItem(Medicine medicine, long units, BigDecimal unitPrice) {
        this.medicine = medicine;
        this.units = units;
        this.unitPrice = unitPrice;
    }

    public Medicine getMedicine() { return medicine; }
    public long getUnits() { return units; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public boolean isAvailable() { return units > 0; }
}
