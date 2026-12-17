package com.pharmacy.delivery.entity;

public enum DeliveryStatus {

    ASSIGNED("Waiting for acceptance"),
    ACCEPTED("Accepted"),
    PICKED_UP("Picked up"),
    OUT_FOR_DELIVERY("Out for delivery"),
    DELIVERED("Delivered"),
    FAILED("Failed"),
    DECLINED("Declined");

    private final String label;

    DeliveryStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public boolean isActive() {
        return this == ACCEPTED || this == PICKED_UP || this == OUT_FOR_DELIVERY;
    }
}
