package com.pharmacy.reconciliation.entity;

public enum CountStatus {

    OPEN("Counting in progress"),
    SUBMITTED("Submitted");

    private final String label;

    CountStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
