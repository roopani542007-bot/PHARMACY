package com.pharmacy.inventory.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** What the pharmacist types on the Smart Stock Entry page (manual entry for now). */
public class StockEntryForm {

    @NotNull(message = "Please choose a medicine")
    private Long medicineId;

    @NotNull(message = "Please choose a branch")
    private Long branchId;

    @NotBlank(message = "Batch number is required")
    @Pattern(regexp = "^[A-Za-z0-9][A-Za-z0-9\\-/]{1,29}$",
             message = "Batch number must be 2 to 30 characters: letters, digits, - or /")
    private String batchNumber;

    @NotNull(message = "Manufacturing date is required")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate manufactureDate;

    @NotNull(message = "Expiry date is required")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate expiryDate;

    @NotNull(message = "Quantity is required")
    @Min(value = 1, message = "Quantity must be at least 1")
    @Max(value = 1000000, message = "Quantity is too large")
    private Integer quantity;

    @NotNull(message = "Purchase price is required")
    @DecimalMin(value = "0.01", message = "Purchase price must be greater than 0")
    @Digits(integer = 8, fraction = 2, message = "Use at most 2 decimal places")
    private BigDecimal purchasePrice;

    @NotNull(message = "Selling price is required")
    @DecimalMin(value = "0.01", message = "Selling price must be greater than 0")
    @Digits(integer = 8, fraction = 2, message = "Use at most 2 decimal places")
    private BigDecimal sellingPrice;

    @Size(max = 200, message = "Note must be at most 200 characters")
    private String note;

    /** Ticked by the user to accept the warnings shown. */
    private boolean confirmWarnings;

    /** Identifies WHICH warnings the user accepted, so changed data cannot sneak past. */
    private String warningKey;

    public Long getMedicineId() { return medicineId; }
    public void setMedicineId(Long medicineId) { this.medicineId = medicineId; }

    public Long getBranchId() { return branchId; }
    public void setBranchId(Long branchId) { this.branchId = branchId; }

    public String getBatchNumber() { return batchNumber; }
    public void setBatchNumber(String batchNumber) { this.batchNumber = batchNumber; }

    public LocalDate getManufactureDate() { return manufactureDate; }
    public void setManufactureDate(LocalDate manufactureDate) { this.manufactureDate = manufactureDate; }

    public LocalDate getExpiryDate() { return expiryDate; }
    public void setExpiryDate(LocalDate expiryDate) { this.expiryDate = expiryDate; }

    public Integer getQuantity() { return quantity; }
    public void setQuantity(Integer quantity) { this.quantity = quantity; }

    public BigDecimal getPurchasePrice() { return purchasePrice; }
    public void setPurchasePrice(BigDecimal purchasePrice) { this.purchasePrice = purchasePrice; }

    public BigDecimal getSellingPrice() { return sellingPrice; }
    public void setSellingPrice(BigDecimal sellingPrice) { this.sellingPrice = sellingPrice; }

    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }

    public boolean isConfirmWarnings() { return confirmWarnings; }
    public void setConfirmWarnings(boolean confirmWarnings) { this.confirmWarnings = confirmWarnings; }

    public String getWarningKey() { return warningKey; }
    public void setWarningKey(String warningKey) { this.warningKey = warningKey; }
}
