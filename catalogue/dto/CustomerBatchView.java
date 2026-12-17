package com.pharmacy.catalogue.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Feature 9: the batch information a CUSTOMER may see.
 * It has NO purchase price, NO supplier and NO exact stock quantity.
 */
public class CustomerBatchView {

    private final String batchNumber;
    private final LocalDate manufactureDate;
    private final LocalDate expiryDate;
    private final BigDecimal unitPrice;

    public CustomerBatchView(String batchNumber, LocalDate manufactureDate,
                             LocalDate expiryDate, BigDecimal unitPrice) {
        this.batchNumber = batchNumber;
        this.manufactureDate = manufactureDate;
        this.expiryDate = expiryDate;
        this.unitPrice = unitPrice;
    }

    public String getBatchNumber() { return batchNumber; }
    public LocalDate getManufactureDate() { return manufactureDate; }
    public LocalDate getExpiryDate() { return expiryDate; }
    public BigDecimal getUnitPrice() { return unitPrice; }
}
