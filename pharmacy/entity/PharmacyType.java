package com.pharmacy.pharmacy.entity;

/** The two pharmacy modes supported by the one application. */
public enum PharmacyType {

    SMALL("Small Pharmacy"),
    LARGE("Large / Hospital Pharmacy");

    private final String label;

    PharmacyType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
