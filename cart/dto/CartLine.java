package com.pharmacy.cart.dto;

import java.math.BigDecimal;

import com.pharmacy.medicine.entity.Medicine;

/** One line of the cart page with the current price and a problem message, if any. */
public class CartLine {

    private final Long itemId;
    private final Medicine medicine;
    private final int quantity;
    private final BigDecimal unitPrice;
    private final BigDecimal lineTotal;
    private final long availableUnits;
    private final String problem;

    public CartLine(Long itemId, Medicine medicine, int quantity, BigDecimal unitPrice,
                    BigDecimal lineTotal, long availableUnits, String problem) {
        this.itemId = itemId;
        this.medicine = medicine;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
        this.lineTotal = lineTotal;
        this.availableUnits = availableUnits;
        this.problem = problem;
    }

    public Long getItemId() { return itemId; }
    public Medicine getMedicine() { return medicine; }
    public int getQuantity() { return quantity; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public BigDecimal getLineTotal() { return lineTotal; }
    public long getAvailableUnits() { return availableUnits; }
    public String getProblem() { return problem; }
}
