package com.pharmacy.inventory.entity;

/** The kinds of stock change we record (Feature 3). */
public enum MovementType {

    STOCK_IN("Stock added"),
    SALE("Sale"),
    RETURN("Return"),
    TRANSFER_OUT("Transfer out"),
    TRANSFER_IN("Transfer in"),
    ADJUSTMENT("Manual adjustment");

    private final String label;

    MovementType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
