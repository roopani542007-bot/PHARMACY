package com.pharmacy.medicine.dto;

import com.pharmacy.medicine.entity.Medicine;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** What the pharmacist types on the Add / Edit medicine page. */
public class MedicineForm {

    @NotBlank(message = "Medicine name is required")
    @Size(max = 150, message = "Name must be at most 150 characters")
    private String name;

    @Size(max = 150, message = "Generic name must be at most 150 characters")
    private String genericName;

    @NotBlank(message = "Strength is required (example: 500mg)")
    @Size(max = 50, message = "Strength must be at most 50 characters")
    private String strength;

    @NotBlank(message = "Please choose the dosage form")
    private String dosageForm;

    @Size(max = 120, message = "Manufacturer must be at most 120 characters")
    private String manufacturer;

    @NotNull(message = "Please choose a category")
    private Long categoryId;

    private boolean requiresPrescription;

    private boolean critical;

    @NotNull(message = "Reorder level is required")
    @Min(value = 0, message = "Reorder level cannot be negative")
    @Max(value = 100000, message = "Reorder level is too large")
    private Integer reorderLevel = 10;

    @Pattern(regexp = "^[A-Za-z0-9\\-]{0,50}$", message = "Barcode may contain only letters, digits and hyphens")
    private String barcode;

    private boolean active = true;

    /** Fills the form from an existing medicine (used on the Edit page). */
    public static MedicineForm from(Medicine m) {
        MedicineForm f = new MedicineForm();
        f.name = m.getName();
        f.genericName = m.getGenericName();
        f.strength = m.getStrength();
        f.dosageForm = m.getDosageForm();
        f.manufacturer = m.getManufacturer();
        f.categoryId = m.getCategory().getId();
        f.requiresPrescription = m.isRequiresPrescription();
        f.critical = m.isCritical();
        f.reorderLevel = m.getReorderLevel();
        f.barcode = m.getBarcode();
        f.active = m.isActive();
        return f;
    }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getGenericName() { return genericName; }
    public void setGenericName(String genericName) { this.genericName = genericName; }

    public String getStrength() { return strength; }
    public void setStrength(String strength) { this.strength = strength; }

    public String getDosageForm() { return dosageForm; }
    public void setDosageForm(String dosageForm) { this.dosageForm = dosageForm; }

    public String getManufacturer() { return manufacturer; }
    public void setManufacturer(String manufacturer) { this.manufacturer = manufacturer; }

    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }

    public boolean isRequiresPrescription() { return requiresPrescription; }
    public void setRequiresPrescription(boolean requiresPrescription) { this.requiresPrescription = requiresPrescription; }

    public boolean isCritical() { return critical; }
    public void setCritical(boolean critical) { this.critical = critical; }

    public Integer getReorderLevel() { return reorderLevel; }
    public void setReorderLevel(Integer reorderLevel) { this.reorderLevel = reorderLevel; }

    public String getBarcode() { return barcode; }
    public void setBarcode(String barcode) { this.barcode = barcode; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
