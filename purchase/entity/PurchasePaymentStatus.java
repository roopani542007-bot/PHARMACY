package com.pharmacy.purchase.entity;

public enum PurchasePaymentStatus {

    UNPAID("Unpaid"),
    PAID("Paid");

    private final String label;

    PurchasePaymentStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
