package com.pharmacy.order.entity;

/** All the stages of an order (Feature 10), plus the ways an order can end early or fail. */
public enum OrderStatus {

    PLACED("Order placed"),
    PRESCRIPTION_REVIEW("Prescription under review"),
    CLARIFICATION_REQUESTED("Clarification requested"),
    PRESCRIPTION_APPROVED("Prescription approved"),
    CONFIRMED("Order confirmed"),
    PACKED("Order packed"),
    ASSIGNED_FOR_DELIVERY("Assigned for delivery"),
    PICKED_UP("Picked up"),
    OUT_FOR_DELIVERY("Out for delivery"),
    DELIVERED("Delivered"),
    DELIVERY_FAILED("Delivery failed"),
    REJECTED("Rejected by pharmacy"),
    CANCELLED("Cancelled by customer");

    private final String label;

    OrderStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /** The order has ended and will not change any more. (A failed delivery can still be reassigned.) */
    public boolean isFinished() {
        return this == DELIVERED || this == REJECTED || this == CANCELLED;
    }

    /** Stock has not been taken yet, so the order can still be cancelled or rejected freely. */
    public boolean isBeforeConfirmation() {
        return this == PLACED || this == PRESCRIPTION_REVIEW
                || this == CLARIFICATION_REQUESTED || this == PRESCRIPTION_APPROVED;
    }

    /** A delivery partner is working on this order right now. */
    public boolean isInDelivery() {
        return this == ASSIGNED_FOR_DELIVERY || this == PICKED_UP || this == OUT_FOR_DELIVERY;
    }
}
