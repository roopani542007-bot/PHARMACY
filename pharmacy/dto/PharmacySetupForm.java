package com.pharmacy.pharmacy.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** What the owner types when registering the pharmacy. */
public class PharmacySetupForm {

    @NotBlank(message = "Pharmacy name is required")
    @Size(max = 120, message = "Name must be at most 120 characters")
    private String name;

    @NotBlank(message = "Please choose the pharmacy type")
    @Pattern(regexp = "SMALL|LARGE", message = "Please choose Small or Large")
    private String pharmacyType;

    @NotBlank(message = "License number is required")
    @Size(max = 60, message = "License number must be at most 60 characters")
    private String licenseNumber;

    @NotBlank(message = "Address is required")
    @Size(max = 255, message = "Address must be at most 255 characters")
    private String address;

    @NotBlank(message = "City is required")
    @Size(max = 80, message = "City must be at most 80 characters")
    private String city;

    @NotBlank(message = "Phone number is required")
    @Pattern(regexp = "^[0-9+ \\-]{7,15}$", message = "Enter a valid phone number (7 to 15 digits)")
    private String phone;

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getPharmacyType() { return pharmacyType; }
    public void setPharmacyType(String pharmacyType) { this.pharmacyType = pharmacyType; }

    public String getLicenseNumber() { return licenseNumber; }
    public void setLicenseNumber(String licenseNumber) { this.licenseNumber = licenseNumber; }

    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }

    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
}
