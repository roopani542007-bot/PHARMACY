package com.pharmacy.delivery.dto;

import com.pharmacy.delivery.entity.DeliveryPartner;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class DeliveryPartnerForm {

    @NotBlank(message = "Please choose the vehicle type")
    private String vehicleType;

    @NotBlank(message = "Vehicle number is required")
    @Pattern(regexp = "^[A-Za-z0-9 \\-]{4,20}$", message = "Enter a valid vehicle number (4 to 20 letters or digits)")
    private String vehicleNumber;

    @NotBlank(message = "Service area is required")
    @Size(max = 120, message = "Service area must be at most 120 characters")
    private String serviceArea;

    private boolean available = true;

    public static DeliveryPartnerForm from(DeliveryPartner p) {
        DeliveryPartnerForm f = new DeliveryPartnerForm();
        f.vehicleType = p.getVehicleType();
        f.vehicleNumber = p.getVehicleNumber();
        f.serviceArea = p.getServiceArea();
        f.available = p.isAvailable();
        return f;
    }

    public String getVehicleType() { return vehicleType; }
    public void setVehicleType(String vehicleType) { this.vehicleType = vehicleType; }

    public String getVehicleNumber() { return vehicleNumber; }
    public void setVehicleNumber(String vehicleNumber) { this.vehicleNumber = vehicleNumber; }

    public String getServiceArea() { return serviceArea; }
    public void setServiceArea(String serviceArea) { this.serviceArea = serviceArea; }

    public boolean isAvailable() { return available; }
    public void setAvailable(boolean available) { this.available = available; }
}
