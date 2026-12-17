package com.pharmacy.reconciliation.entity;

import java.time.LocalDate;

import com.pharmacy.inventory.entity.Inventory;
import com.pharmacy.medicine.entity.MedicineBatch;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/** One batch row of a count: what the system says, and what was physically counted. */
@Entity
@Table(name = "stock_count_items")
public class StockCountItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "count_id", nullable = false)
    private StockCount count;

    @ManyToOne(optional = false)
    @JoinColumn(name = "inventory_id", nullable = false)
    private Inventory inventory;

    @ManyToOne(optional = false)
    @JoinColumn(name = "batch_id", nullable = false)
    private MedicineBatch batch;

    @Column(name = "medicine_name", nullable = false, length = 220)
    private String medicineName;

    @Column(name = "batch_number", nullable = false, length = 30)
    private String batchNumber;

    @Column(name = "expiry_date", nullable = false)
    private LocalDate expiryDate;

    @Column(name = "recorded_quantity", nullable = false)
    private int recordedQuantity;

    @Column(name = "counted_quantity")
    private Integer countedQuantity;

    public Integer getDifference() {
        return countedQuantity == null ? null : countedQuantity - recordedQuantity;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public StockCount getCount() { return count; }
    public void setCount(StockCount count) { this.count = count; }

    public Inventory getInventory() { return inventory; }
    public void setInventory(Inventory inventory) { this.inventory = inventory; }

    public MedicineBatch getBatch() { return batch; }
    public void setBatch(MedicineBatch batch) { this.batch = batch; }

    public String getMedicineName() { return medicineName; }
    public void setMedicineName(String medicineName) { this.medicineName = medicineName; }

    public String getBatchNumber() { return batchNumber; }
    public void setBatchNumber(String batchNumber) { this.batchNumber = batchNumber; }

    public LocalDate getExpiryDate() { return expiryDate; }
    public void setExpiryDate(LocalDate expiryDate) { this.expiryDate = expiryDate; }

    public int getRecordedQuantity() { return recordedQuantity; }
    public void setRecordedQuantity(int recordedQuantity) { this.recordedQuantity = recordedQuantity; }

    public Integer getCountedQuantity() { return countedQuantity; }
    public void setCountedQuantity(Integer countedQuantity) { this.countedQuantity = countedQuantity; }
}
