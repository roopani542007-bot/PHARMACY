package com.pharmacy.purchase.dto;

/** What the pharmacist typed for ONE item of the delivery (kept as text and checked by the service). */
public class ReceiveLine {

    private final Long itemId;
    private final String received;
    private final String damaged;
    private final String batch;
    private final String manufactureDate;
    private final String expiryDate;
    private final String sellingPrice;

    public ReceiveLine(Long itemId, String received, String damaged, String batch,
                       String manufactureDate, String expiryDate, String sellingPrice) {
        this.itemId = itemId;
        this.received = received;
        this.damaged = damaged;
        this.batch = batch;
        this.manufactureDate = manufactureDate;
        this.expiryDate = expiryDate;
        this.sellingPrice = sellingPrice;
    }

    public Long getItemId() { return itemId; }
    public String getReceived() { return received; }
    public String getDamaged() { return damaged; }
    public String getBatch() { return batch; }
    public String getManufactureDate() { return manufactureDate; }
    public String getExpiryDate() { return expiryDate; }
    public String getSellingPrice() { return sellingPrice; }
}
