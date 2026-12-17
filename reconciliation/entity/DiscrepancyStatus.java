package com.pharmacy.reconciliation.entity;

public enum DiscrepancyStatus {

    PENDING("Needs investigation"),
    INVESTIGATED("Waiting for owner approval"),
    APPROVED("Approved - stock adjusted"),
    REJECTED("Rejected - no change");

    private final String label;

    DiscrepancyStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public boolean isOpen() {
        return this == PENDING || this == INVESTIGATED;
    }
}
