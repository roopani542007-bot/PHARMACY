package com.pharmacy.purchase.entity;

/** The life of a purchase order, from the pharmacy's request to the received stock. */
public enum PurchaseStatus {

    DRAFT("Draft"),
    REQUESTED("Waiting for quotation"),
    QUOTED("Quotation received"),
    DECLINED("Declined by supplier"),
    ORDERED("Ordered, waiting for supplier confirmation"),
    CONFIRMED("Confirmed by supplier"),
    DISPATCHED("Dispatched by supplier"),
    RECEIVED("Received"),
    CANCELLED("Cancelled");

    private final String label;

    PurchaseStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public boolean isClosed() {
        return this == DECLINED || this == RECEIVED || this == CANCELLED;
    }
}
