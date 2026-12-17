# Smart Pharmacy - complete project (all phases)

Spring Boot 3.5 + Thymeleaf + MySQL. Java 17.

## Set up (first time)
1. In MySQL Workbench run the files in `sql/` **in order, once each**: 01, 02, 03, 04, 05, 06, 07.
   (The final features added in this version need **no new tables**.)
2. Put your MySQL password in `src/main/resources/application.properties`.
3. `mvn spring-boot:run`, then open http://localhost:8080

## What was added in this final version
Every menu item that was marked "Soon" is now a working page.

| Portal | Menu item | URL | Notes |
|---|---|---|---|
| Staff (all pharmacies) | Expiry Management | `/pharmacist/expiry` | Buckets: expired, 30, 60, 90 days. Pharmacist / Inventory Manager can write off expired stock (stock movement + audit log + owner notification). |
| Staff (all pharmacies) | Profile and Settings | `/pharmacist/settings` | Change name, phone, password (BCrypt, current password required). |
| Staff (large) | FEFO Management | `/pharmacist/fefo` | Per medicine, batches in the order they are sold; expired batches flagged. |
| Staff (large) | Demand Prediction | `/pharmacist/demand` | Weighted moving average of sales (60% last 30 days, 40% days 31-90), 30-day forecast, days of cover, risk, suggested order quantity. |
| Staff (large) | Stock Reports | `/pharmacist/reports` | Stock and value by medicine, movement summary, CSV download for Excel. |
| Owner | Dashboard Overview | `/owner/dashboard` | New summary cards (30-day sales, open orders, stock value, alerts). |
| Owner | Sales Analytics | `/owner/sales-analytics` | Revenue, bills, average bill, daily/monthly series, top medicines, order status, payment methods. |
| Owner | Purchase Reports | `/owner/purchase-reports` | Spend by supplier and month, received value, paid / unpaid invoices. |
| Owner | Inventory Reports | `/owner/inventory-reports` | Stock value (cost / selling), by category, expired and expiring value, slow-moving stock. |
| Owner | Customer Management | `/owner/customers` | Customers who ordered online: orders, delivered, spent, last order, search. |
| Owner (large) | Stock Monitoring | `/owner/stock-monitoring` | Per-branch position, low-stock alerts, latest stock movements. |
| Owner (large) | Financial Summary | `/owner/financial-summary` | Revenue, cost of sales, gross profit and margin, write-off and count-adjustment losses, supplier payables, 6-month table. |
| Owner (large) | User Permissions | `/owner/permissions` | Role / permission table and changing a staff member's role (audited). |

Code for these lives in `com.pharmacy.insight` (reports, forecast, expiry), `com.pharmacy.account` (settings)
and `OwnerPermissionsController` in `com.pharmacy.owner`.
Access rules are in `SecurityConfig`; the menu is in `MenuService`.

## Roles
OWNER, PHARMACIST, INVENTORY_MANAGER, PROCUREMENT_OFFICER, AUDITOR (large pharmacies only), SUPPLIER, DELIVERY_PARTNER, CUSTOMER.
