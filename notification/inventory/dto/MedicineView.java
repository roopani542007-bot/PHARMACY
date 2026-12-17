package com.pharmacy.inventory.dto;

import com.pharmacy.medicine.entity.Medicine;

/** A medicine together with its total stock, for the Medicine Inventory list. */
public class MedicineView {

    private final Medicine medicine;
    private final long totalStock;

    public MedicineView(Medicine medicine, long totalStock) {
        this.medicine = medicine;
        this.totalStock = totalStock;
    }

    public Medicine getMedicine() { return medicine; }

    public long getTotalStock() { return totalStock; }

    /** OUT (no stock), LOW (at or below the reorder level) or OK. */
    public String getStatus() {
        if (totalStock <= 0) {
            return "OUT";
        } else if (totalStock <= medicine.getReorderLevel()) {
            return "LOW";
        }
        return "OK";
    }
}
