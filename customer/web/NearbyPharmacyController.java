package com.pharmacy.customer.web;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;

import com.pharmacy.auth.entity.User;
import com.pharmacy.catalogue.repository.EligibleStockRepository;
import com.pharmacy.catalogue.repository.PharmacySearchRepository;
import com.pharmacy.core.security.CurrentUserService;
import com.pharmacy.notification.service.NotificationService;
import com.pharmacy.pharmacy.entity.Pharmacy;

/**
 * "Nearby Pharmacies": find which participating pharmacies have a medicine,
 * and ask a pharmacist for help when it is not available.
 * Only "available" is shown, never the exact stock.
 */
@Controller
public class NearbyPharmacyController {

    private final CurrentUserService currentUserService;
    private final EligibleStockRepository stockRepository;
    private final PharmacySearchRepository pharmacyRepository;
    private final NotificationService notificationService;

    public NearbyPharmacyController(CurrentUserService currentUserService,
                                    EligibleStockRepository stockRepository,
                                    PharmacySearchRepository pharmacyRepository,
                                    NotificationService notificationService) {
        this.currentUserService = currentUserService;
        this.stockRepository = stockRepository;
        this.pharmacyRepository = pharmacyRepository;
        this.notificationService = notificationService;
    }

    @GetMapping("/customer/nearby")
    @Transactional(readOnly = true)
    public String nearby(@RequestParam(name = "q", required = false) String q,
                         @RequestParam(name = "city", required = false) String city,
                         Model model) {
        String medicine = q == null ? "" : q.trim();
        String cityFilter = city == null ? "" : city.trim().toLowerCase();
        List<Pharmacy> found = new ArrayList<>();

        if (!medicine.isEmpty()) {
            Map<Long, Long> unitsByPharmacy = new HashMap<>();
            for (Object[] row : stockRepository.pharmaciesWithMedicine(medicine, LocalDate.now())) {
                unitsByPharmacy.put(((Number) row[0]).longValue(), ((Number) row[1]).longValue());
            }
            for (Pharmacy p : pharmacyRepository.findAllById(unitsByPharmacy.keySet())) {
                if (cityFilter.isEmpty() || p.getCity().toLowerCase().contains(cityFilter)) {
                    found.add(p);
                }
            }
            found.sort((a, b) -> a.getName().compareToIgnoreCase(b.getName()));
        }
        model.addAttribute("results", found);
        model.addAttribute("q", medicine);
        model.addAttribute("city", city == null ? "" : city);
        model.addAttribute("searched", !medicine.isEmpty());
        model.addAttribute("pharmacies", pharmacyRepository.search(""));
        return "customer/nearby";
    }

    /** Customer asks a pharmacist to help find a medicine that is not available. */
    @PostMapping("/customer/assistance")
    public String requestAssistance(Principal principal,
                                    @RequestParam("pharmacyId") Long pharmacyId,
                                    @RequestParam("medicineName") String medicineName,
                                    @RequestParam(name = "message", required = false) String message,
                                    @RequestParam(name = "back", required = false) String back,
                                    RedirectAttributes redirectAttributes) {
        User user = currentUserService.getUser(principal);
        String name = medicineName == null ? "" : medicineName.trim();
        String text = message == null ? "" : message.trim();
        String redirect = "/customer/nearby";

        if (name.isEmpty() || name.length() > 150 || text.length() > 250
                || !pharmacyRepository.existsById(pharmacyId)) {
            redirectAttributes.addFlashAttribute("flashError", "Please enter the medicine name (and a short message of up to 250 characters).");
            return "redirect:" + redirect;
        }
        notificationService.notifyPharmacists(pharmacyId, "Customer needs help finding a medicine",
                user.getFullName() + " (phone " + user.getPhone() + ") asks about: " + name
                        + (text.isEmpty() ? "" : ". Message: " + text),
                "/pharmacist/notifications");
        notificationService.notifyUser(user.getId(), "Assistance requested",
                "Your request about " + name + " was sent to the pharmacist. They will contact you.",
                "/customer/notifications");
        redirectAttributes.addFlashAttribute("flashSuccess", "Your request was sent to the pharmacist.");
        return "redirect:" + redirect;
    }
}
