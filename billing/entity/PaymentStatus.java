package com.pharmacy.billing.entity;

public enum PaymentStatus {

    PENDING("Pending"),
    PAID("Paid"),
    CANCELLED("Cancelled");

    private final String label;

    PaymentStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
