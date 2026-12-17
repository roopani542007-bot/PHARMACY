package com.pharmacy.account.web;

import java.security.Principal;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pharmacy.audit.service.AuditService;
import com.pharmacy.auth.entity.User;
import com.pharmacy.auth.repository.UserRepository;
import com.pharmacy.core.security.CurrentUserService;

/** "Profile and Settings" for pharmacy staff: change your name, phone and password. */
@Controller
public class AccountController {

    private final CurrentUserService currentUserService;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    public AccountController(CurrentUserService currentUserService,
                             UserRepository userRepository,
                             PasswordEncoder passwordEncoder,
                             AuditService auditService) {
        this.currentUserService = currentUserService;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
    }

    @GetMapping("/pharmacist/settings")
    public String page(Principal principal, Model model) {
        model.addAttribute("account", currentUserService.requirePharmacyUser(principal));
        return "account/settings";
    }

    @PostMapping("/pharmacist/settings/profile")
    public String saveProfile(Principal principal,
                              @RequestParam("fullName") String fullName,
                              @RequestParam("phone") String phone,
                              RedirectAttributes ra) {
        User user = currentUserService.requirePharmacyUser(principal);
        String name = fullName == null ? "" : fullName.trim();
        String tel = phone == null ? "" : phone.trim();
        if (name.length() < 2 || name.length() > 100) {
            ra.addFlashAttribute("flashError", "Please enter your full name (2 to 100 characters).");
        } else if (!tel.matches("[0-9+\\-() ]{7,20}")) {
            ra.addFlashAttribute("flashError", "Please enter a valid phone number (7 to 20 digits).");
        } else {
            user.setFullName(name);
            user.setPhone(tel);
            userRepository.save(user);
            ra.addFlashAttribute("flashSuccess", "Your profile was updated.");
        }
        return "redirect:/pharmacist/settings";
    }

    @PostMapping("/pharmacist/settings/password")
    public String changePassword(Principal principal,
                                 @RequestParam("currentPassword") String current,
                                 @RequestParam("newPassword") String newPassword,
                                 @RequestParam("confirmPassword") String confirm,
                                 RedirectAttributes ra) {
        User user = currentUserService.requirePharmacyUser(principal);
        if (!passwordEncoder.matches(current, user.getPasswordHash())) {
            ra.addFlashAttribute("flashError", "Your current password is not correct.");
        } else if (newPassword == null || newPassword.length() < 8 || newPassword.length() > 72) {
            ra.addFlashAttribute("flashError", "The new password must be 8 to 72 characters long.");
        } else if (!newPassword.equals(confirm)) {
            ra.addFlashAttribute("flashError", "The new password and its confirmation are not the same.");
        } else if (passwordEncoder.matches(newPassword, user.getPasswordHash())) {
            ra.addFlashAttribute("flashError", "Please choose a password different from the current one.");
        } else {
            user.setPasswordHash(passwordEncoder.encode(newPassword));
            userRepository.save(user);
            auditService.log(user, user.getPharmacy().getId(), "PASSWORD_CHANGED", "User", user.getId(),
                    user.getFullName() + " changed their password.");
            ra.addFlashAttribute("flashSuccess", "Your password was changed.");
        }
        return "redirect:/pharmacist/settings";
    }
}
