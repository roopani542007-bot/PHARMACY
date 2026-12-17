package com.pharmacy.billing.entity;

/** ONLINE = bill made from a customer order. WALK_IN = counter (POS) sale in the shop. */
public enum SaleType {
    ONLINE("Online order"),
    WALK_IN("Walk-in (POS)");

    private final String label;

    SaleType(String label) { this.label = label; }

    public String getLabel() { return label; }
}
