package com.pharmacy.insight.web;

import java.nio.charset.StandardCharsets;
import java.security.Principal;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pharmacy.auth.entity.User;
import com.pharmacy.core.exception.BusinessException;
import com.pharmacy.core.security.CurrentUserService;
import com.pharmacy.insight.service.ExpiryService;
import com.pharmacy.insight.service.ForecastService;
import com.pharmacy.insight.service.StockReportService;

/**
 * Staff-portal pages: Expiry Management (every pharmacy), and FEFO Management,
 * Demand Prediction and Stock Reports (large pharmacies). Who may open which URL is set in SecurityConfig;
 * writing stock off needs the pharmacist or inventory manager role.
 */
@Controller
public class StaffInsightController {

    private final CurrentUserService currentUserService;
    private final ExpiryService expiryService;
    private final ForecastService forecastService;
    private final StockReportService stockReportService;

    public StaffInsightController(CurrentUserService currentUserService,
                                  ExpiryService expiryService,
                                  ForecastService forecastService,
                                  StockReportService stockReportService) {
        this.currentUserService = currentUserService;
        this.expiryService = expiryService;
        this.forecastService = forecastService;
        this.stockReportService = stockReportService;
    }

    // ---------------- Expiry Management ----------------
    @GetMapping("/pharmacist/expiry")
    public String expiry(Principal principal, Model model) {
        User user = currentUserService.requirePharmacyUser(principal);
        String role = user.getRole().getName();
        model.addAttribute("overview", expiryService.overview(user.getPharmacy().getId()));
        model.addAttribute("canEdit", "PHARMACIST".equals(role) || "INVENTORY_MANAGER".equals(role));
        return "insight/expiry";
    }

    @PostMapping("/pharmacist/expiry/{id}/write-off")
    public String writeOff(Principal principal, @PathVariable("id") Long id, RedirectAttributes ra) {
        User user = currentUserService.requirePharmacyUser(principal);
        try {
            int units = expiryService.writeOff(user, id);
            ra.addFlashAttribute("flashSuccess", units + " expired units were written off.");
        } catch (BusinessException e) {
            ra.addFlashAttribute("flashError", e.getMessage());
        }
        return "redirect:/pharmacist/expiry";
    }

    @PostMapping("/pharmacist/expiry/write-off-all")
    public String writeOffAll(Principal principal, RedirectAttributes ra) {
        User user = currentUserService.requirePharmacyUser(principal);
        try {
            int batches = expiryService.writeOffAllExpired(user);
            ra.addFlashAttribute("flashSuccess", batches + " expired batches were written off.");
        } catch (BusinessException e) {
            ra.addFlashAttribute("flashError", e.getMessage());
        }
        return "redirect:/pharmacist/expiry";
    }

    // ---------------- FEFO Management (large) ----------------
    @GetMapping("/pharmacist/fefo")
    public String fefo(Principal principal, Model model) {
        User user = currentUserService.requireLargePharmacy(principal);
        model.addAttribute("groups", stockReportService.fefoQueue(user.getPharmacy().getId()));
        return "insight/fefo";
    }

    // ---------------- Demand Prediction (large) ----------------
    @GetMapping("/pharmacist/demand")
    public String demand(Principal principal, Model model) {
        User user = currentUserService.requireLargePharmacy(principal);
        model.addAttribute("rows", forecastService.forecast(user.getPharmacy().getId()));
        model.addAttribute("horizon", ForecastService.HORIZON_DAYS);
        model.addAttribute("safety", ForecastService.SAFETY_DAYS);
        return "insight/demand";
    }

    // ---------------- Stock Reports (large) ----------------
    @GetMapping("/pharmacist/reports")
    public String reports(Principal principal,
                          @RequestParam(name = "days", required = false) Integer days,
                          Model model) {
        User user = currentUserService.requireLargePharmacy(principal);
        int period = (days != null && (days == 7 || days == 30 || days == 90)) ? days : 30;
        model.addAttribute("report", stockReportService.stockReport(user.getPharmacy().getId(), period));
        model.addAttribute("days", period);
        return "insight/stock-report";
    }

    @GetMapping("/pharmacist/reports/stock.csv")
    public ResponseEntity<byte[]> stockCsv(Principal principal) {
        User user = currentUserService.requireLargePharmacy(principal);
        String csv = "﻿" + stockReportService.stockReportCsv(user.getPharmacy().getId());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"stock-report.csv\"")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(csv.getBytes(StandardCharsets.UTF_8));
    }
}
