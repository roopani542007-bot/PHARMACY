package com.pharmacy.pos.web;

import java.math.BigDecimal;
import java.security.Principal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import com.pharmacy.auth.entity.User;
import com.pharmacy.billing.entity.Sale;
import com.pharmacy.core.exception.BusinessException;
import com.pharmacy.core.security.CurrentUserService;
import com.pharmacy.pos.entity.WalkInCustomer;
import com.pharmacy.pos.service.PosService;
import com.pharmacy.pos.service.WalkInCustomerService;
import com.pharmacy.pos.service.WalkInReportService;

/** The counter (POS) billing screen. Pharmacist only (see SecurityConfig). */
@Controller
public class PosController {

    private final CurrentUserService currentUserService;
    private final PosService posService;
    private final WalkInCustomerService customerService;
    private final WalkInReportService reportService;

    public PosController(CurrentUserService currentUserService, PosService posService,
                         WalkInCustomerService customerService, WalkInReportService reportService) {
        this.currentUserService = currentUserService;
        this.posService = posService;
        this.customerService = customerService;
        this.reportService = reportService;
    }

    @GetMapping("/pharmacist/pos")
    public String screen(Principal principal, Model model) {
        User user = currentUserService.requirePharmacyUser(principal);
        model.addAttribute("today", reportService.today(user.getPharmacy().getId()));
        return "pos/pos";
    }

    @GetMapping("/pharmacist/pos/search")
    @ResponseBody
    public List<PosService.StockHit> search(Principal principal, @RequestParam("q") String q) {
        User user = currentUserService.requirePharmacyUser(principal);
        return posService.search(user.getPharmacy().getId(), q);
    }

    @GetMapping("/pharmacist/pos/customer")
    @ResponseBody
    public Map<String, Object> customer(Principal principal, @RequestParam("phone") String phone) {
        User user = currentUserService.requirePharmacyUser(principal);
        WalkInCustomer c = customerService.findByPhone(user.getPharmacy().getId(), phone);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("found", c != null);
        if (c != null) {
            out.put("id", c.getId());
            out.put("name", c.getName());
            out.put("age", c.getAge());
        }
        return out;
    }

    /** Called by the counter screen with fetch(). Returns JSON: where to go on success, or the error message. */
    @PostMapping("/pharmacist/pos/checkout")
    public ResponseEntity<Map<String, Object>> checkout(
            Principal principal,
            @RequestParam(name = "medicineId", required = false) List<Long> medicineIds,
            @RequestParam(name = "quantity", required = false) List<Integer> quantities,
            @RequestParam(name = "walkInCustomerId", required = false) Long walkInCustomerId,
            @RequestParam(name = "customerName", required = false) String customerName,
            @RequestParam(name = "customerPhone", required = false) String customerPhone,
            @RequestParam(name = "customerAge", required = false) Integer customerAge,
            @RequestParam(name = "doctorName", required = false) String doctorName,
            @RequestParam(name = "prescriptionNumber", required = false) String prescriptionNumber,
            @RequestParam(name = "discount", required = false) BigDecimal discount,
            @RequestParam(name = "paymentMethod", required = false) String paymentMethod,
            @RequestParam(name = "amountReceived", required = false) BigDecimal amountReceived,
            @RequestParam(name = "notes", required = false) String notes) {
        User user = currentUserService.requirePharmacyUser(principal);
        Map<String, Object> out = new LinkedHashMap<>();
        try {
            if (medicineIds == null || quantities == null || medicineIds.size() != quantities.size()) {
                throw new BusinessException("Add at least one medicine to the bill.");
            }
            List<PosService.CartLine> lines = new ArrayList<>();
            for (int i = 0; i < medicineIds.size(); i++) {
                lines.add(new PosService.CartLine(medicineIds.get(i), quantities.get(i) == null ? 0 : quantities.get(i)));
            }
            Sale sale = posService.checkout(user, new PosService.CheckoutRequest(lines, walkInCustomerId,
                    customerName, customerPhone, customerAge, doctorName, prescriptionNumber, discount,
                    paymentMethod, amountReceived, notes));
            out.put("ok", true);
            out.put("url", "/pharmacist/sales/" + sale.getId() + "?created=1");
            return ResponseEntity.ok(out);
        } catch (BusinessException e) {
            out.put("ok", false);
            out.put("error", e.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(out);
        }
    }
}
