package com.pharmacy.core.menu;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;

import com.pharmacy.pharmacy.entity.PharmacyType;

/**
 * Decides which sidebar items each role sees, and whether the pharmacy is
 * Small or Large.
 *
 * HOW TO ADD A FEATURE LATER: find its line below and replace soon(...) with
 * item(...) and the real URL. Nothing else in this file needs to change.
 */
@Service
public class MenuService {

    public List<MenuItem> menuFor(String role, PharmacyType type) {
        boolean large = (type == PharmacyType.LARGE);
        return switch (role) {
            case "CUSTOMER" -> customerMenu();
            case "OWNER" -> (type == null) ? ownerSetupMenu() : ownerMenu(large);
            case "SUPPLIER" -> supplierMenu();
            case "DELIVERY_PARTNER" -> deliveryMenu();
            case "PHARMACIST", "INVENTORY_MANAGER", "PROCUREMENT_OFFICER", "AUDITOR" -> staffMenu(large, role);
            default -> new ArrayList<>();
        };
    }

    public String portalTitle(String role) {
        return switch (role) {
            case "CUSTOMER" -> "Customer Portal";
            case "PHARMACIST" -> "Pharmacist Portal";
            case "INVENTORY_MANAGER" -> "Inventory Manager Portal";
            case "PROCUREMENT_OFFICER" -> "Procurement Officer Portal";
            case "AUDITOR" -> "Auditor Portal";
            case "OWNER" -> "Owner Portal";
            case "SUPPLIER" -> "Supplier Portal";
            case "DELIVERY_PARTNER" -> "Delivery Partner Portal";
            default -> "Smart Pharmacy";
        };
    }

    /** CSS class (defined in app.css) that gives each portal its own colour. */
    public String portalClass(String role) {
        return switch (role) {
            case "CUSTOMER" -> "portal-customer";
            case "OWNER" -> "portal-owner";
            case "SUPPLIER" -> "portal-supplier";
            case "DELIVERY_PARTNER" -> "portal-delivery";
            default -> "portal-pharmacist";
        };
    }

    // ------------------------------------------------------------------

    private MenuItem item(String label, String url, String icon) {
        return new MenuItem(label, url, icon);
    }

    private MenuItem soon(String label, String icon) {
        return new MenuItem(label, null, icon);
    }

    private List<MenuItem> customerMenu() {
        List<MenuItem> m = new ArrayList<>();
        m.add(item("Home", "/customer/dashboard", "bi-house"));
        m.add(item("Medicine Catalogue", "/customer/pharmacies", "bi-capsule"));
        m.add(item("Shopping Cart", "/customer/cart", "bi-cart"));
        m.add(item("Prescription Upload", "/customer/prescriptions/upload", "bi-file-earmark-medical"));
        m.add(item("My Orders", "/customer/orders", "bi-bag-check"));
        m.add(item("Order Tracking", "/customer/tracking", "bi-truck"));
        m.add(item("Prescription History", "/customer/prescriptions", "bi-clock-history"));
        m.add(item("Refill Reminders", "/customer/refills", "bi-alarm"));
        m.add(item("Nearby Pharmacies", "/customer/nearby", "bi-geo-alt"));
        m.add(item("Notifications", "/customer/notifications", "bi-bell"));
        m.add(item("Digital Bills", "/customer/bills", "bi-receipt"));
        m.add(item("My Profile", "/customer/profile", "bi-person"));
        return m;
    }

    /**
     * Pharmacist and large-pharmacy staff.
     * - canEdit: may add medicines and stock (pharmacist, inventory manager)
     * - pharmacist: also handles prescriptions, customer orders and billing
     * Auditors and procurement officers get read-only pages.
     */
    private List<MenuItem> staffMenu(boolean large, String role) {
        boolean pharmacist = "PHARMACIST".equals(role);
        boolean canEdit = pharmacist || "INVENTORY_MANAGER".equals(role);

        List<MenuItem> m = new ArrayList<>();
        m.add(item("Dashboard", "/pharmacist/dashboard", "bi-speedometer2"));
        if (canEdit) {
            m.add(item("Medicine Inventory", "/pharmacist/medicines", "bi-capsule"));
            m.add(item("Smart Stock Entry", "/pharmacist/stock-entry", "bi-upc-scan"));
        }
        if (large) {
            m.add(item("Batch Management", "/pharmacist/inventory", "bi-boxes"));
        }
        m.add(item("Stock History", "/pharmacist/stock-history", "bi-clock-history"));
        if (pharmacist) {
            m.add(item("Prescription Requests", "/pharmacist/prescriptions", "bi-file-earmark-medical"));
            m.add(item("Customer Orders", "/pharmacist/orders", "bi-bag-check"));
            m.add(item("POS Billing", "/pharmacist/pos", "bi-upc-scan"));
            m.add(item("Walk-in Customers", "/pharmacist/walk-in-customers", "bi-person-vcard"));
            m.add(item("Sales and Billing", "/pharmacist/sales", "bi-receipt"));
        }
        m.add(item("Purchase Management", "/pharmacist/purchases", "bi-cart-plus"));
        m.add(item("Supplier Management", "/pharmacist/suppliers", "bi-people"));
        if (canEdit) {
            m.add(item("Stock Sharing", "/pharmacist/sharing", "bi-arrow-left-right"));
            m.add(item("Stock Count", "/pharmacist/stock-counts", "bi-clipboard-check"));
        }
        m.add(item("Stock Discrepancy", "/pharmacist/discrepancies", "bi-exclamation-triangle"));
        if ("AUDITOR".equals(role)) {
            m.add(item("Audit Logs", "/pharmacist/audit-logs", "bi-journal-text"));
        }
        m.add(item("Expiry Management", "/pharmacist/expiry", "bi-hourglass-split"));
        if (large) {
            m.add(item("FEFO Management", "/pharmacist/fefo", "bi-sort-numeric-down"));
            m.add(item("Demand Prediction", "/pharmacist/demand", "bi-graph-up-arrow"));
            m.add(item("Stock Reports", "/pharmacist/reports", "bi-bar-chart"));
        }
        m.add(item("Notifications", "/pharmacist/notifications", "bi-bell"));
        m.add(item("Profile and Settings", "/pharmacist/settings", "bi-gear"));
        return m;
    }

    /** Shown to an owner who has not created the pharmacy yet. */
    private List<MenuItem> ownerSetupMenu() {
        List<MenuItem> m = new ArrayList<>();
        m.add(item("Pharmacy Setup", "/owner/setup", "bi-shop"));
        return m;
    }

    private List<MenuItem> ownerMenu(boolean large) {
        List<MenuItem> m = new ArrayList<>();
        m.add(item("Dashboard Overview", "/owner/dashboard", "bi-speedometer2"));
        m.add(item("Sales Analytics", "/owner/sales-analytics", "bi-graph-up"));
        m.add(item("Walk-in Sales", "/owner/walk-in-sales", "bi-shop-window"));
        m.add(item("Purchase Reports", "/owner/purchase-reports", "bi-cart-plus"));
        m.add(item("Inventory Reports", "/owner/inventory-reports", "bi-clipboard-data"));
        m.add(item("Staff Management", "/owner/staff", "bi-person-badge"));
        m.add(item("Stock Approvals", "/owner/discrepancies", "bi-patch-check"));
        m.add(item("Customer Management", "/owner/customers", "bi-people"));
        m.add(item("Supplier Management", "/owner/suppliers", "bi-truck"));
        if (large) {
            m.add(item("Stock Monitoring", "/owner/stock-monitoring", "bi-eye"));
            m.add(item("Financial Summary", "/owner/financial-summary", "bi-cash-coin"));
            m.add(item("Audit Logs", "/owner/audit-logs", "bi-journal-text"));
        }
        m.add(item("Notifications", "/owner/notifications", "bi-bell"));
        m.add(item("Pharmacy Settings", "/owner/settings", "bi-gear"));
        if (large) {
            m.add(item("User Permissions", "/owner/permissions", "bi-shield-lock"));
        }
        return m;
    }

    private List<MenuItem> supplierMenu() {
        List<MenuItem> m = new ArrayList<>();
        m.add(item("Dashboard", "/supplier/dashboard", "bi-speedometer2"));
        m.add(item("Purchase Requests", "/supplier/requests", "bi-inbox"));
        m.add(item("Medicine Catalogue", "/supplier/catalogue", "bi-capsule"));
        m.add(item("Availability Management", "/supplier/availability", "bi-check2-square"));
        m.add(item("Quotations", "/supplier/quotations", "bi-currency-rupee"));
        m.add(item("Purchase Order Confirmation", "/supplier/confirmations", "bi-clipboard-check"));
        m.add(item("Delivery Updates", "/supplier/deliveries", "bi-truck"));
        m.add(item("Invoice Upload", "/supplier/invoices", "bi-upload"));
        m.add(item("Payment Information", "/supplier/payments", "bi-credit-card"));
        m.add(item("Supply History", "/supplier/history", "bi-clock-history"));
        m.add(item("Company Profile", "/supplier/profile", "bi-building"));
        return m;
    }

    private List<MenuItem> deliveryMenu() {
        List<MenuItem> m = new ArrayList<>();
        m.add(item("Dashboard", "/delivery/dashboard", "bi-speedometer2"));
        m.add(item("New Assignments", "/delivery/assignments", "bi-bell"));
        m.add(item("Assigned Orders", "/delivery/orders", "bi-list-check"));
        m.add(item("Pickup Information", "/delivery/pickups", "bi-box-seam"));
        m.add(item("Delivery Details", "/delivery/details", "bi-geo-alt"));
        m.add(item("Delivery Status", "/delivery/status", "bi-truck"));
        m.add(item("Delivery Confirmation", "/delivery/confirmation", "bi-check-circle"));
        m.add(item("Failed Deliveries", "/delivery/failed", "bi-x-circle"));
        m.add(item("Delivery History", "/delivery/history", "bi-clock-history"));
        m.add(item("Profile", "/delivery/profile", "bi-person"));
        return m;
    }
}
