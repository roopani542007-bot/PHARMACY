package com.pharmacy.auth.web;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ModelAttribute;

import com.pharmacy.auth.dto.RegisterForm;
import com.pharmacy.auth.service.AuthService;

import jakarta.validation.Valid;

/** Shows the login and registration pages. (Spring Security handles the actual login.) */
@Controller
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping("/login")
    public String loginPage() {
        return "login";
    }

    @GetMapping("/register")
    public String registerPage(Model model) {
        model.addAttribute("registerForm", new RegisterForm());
        model.addAttribute("roles", AuthService.SELF_REGISTER_ROLES);
        return "register";
    }

    @PostMapping("/register")
    public String registerSubmit(@Valid @ModelAttribute("registerForm") RegisterForm form,
                                 BindingResult result,
                                 Model model) {

        // Extra checks that annotations cannot do
        if (form.getPassword() != null && !form.getPassword().equals(form.getConfirmPassword())) {
            result.rejectValue("confirmPassword", "mismatch", "Passwords do not match");
        }
        if (form.getRole() != null && !authService.isAllowedRole(form.getRole())) {
            result.rejectValue("role", "notAllowed", "This role cannot be chosen here");
        }
        if (form.getEmail() != null && !result.hasFieldErrors("email")
                && authService.emailExists(form.getEmail())) {
            result.rejectValue("email", "duplicate", "This email is already registered");
        }

        if (result.hasErrors()) {
            model.addAttribute("roles", AuthService.SELF_REGISTER_ROLES);
            return "register";
        }

        authService.register(form);
        return "redirect:/login?registered";
    }
}
