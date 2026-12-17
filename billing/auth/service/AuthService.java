package com.pharmacy.auth.service;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pharmacy.auth.dto.RegisterForm;
import com.pharmacy.auth.entity.Role;
import com.pharmacy.auth.entity.User;
import com.pharmacy.auth.repository.RoleRepository;
import com.pharmacy.auth.repository.UserRepository;

/** Business logic for registering new users. */
@Service
public class AuthService {

    /**
     * Roles a person may choose on the PUBLIC registration page.
     * Pharmacists and other staff are NOT listed: the Owner creates their accounts.
     */
    public static final Map<String, String> SELF_REGISTER_ROLES = new LinkedHashMap<>();
    static {
        SELF_REGISTER_ROLES.put("CUSTOMER", "Customer");
        SELF_REGISTER_ROLES.put("OWNER", "Owner / Admin");
        SELF_REGISTER_ROLES.put("SUPPLIER", "Supplier / Distributor");
        SELF_REGISTER_ROLES.put("DELIVERY_PARTNER", "Delivery Partner");
    }

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthService(UserRepository userRepository,
                       RoleRepository roleRepository,
                       PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public boolean emailExists(String email) {
        return userRepository.existsByEmail(email.trim().toLowerCase());
    }

    public boolean isAllowedRole(String roleName) {
        return SELF_REGISTER_ROLES.containsKey(roleName);
    }

    @Transactional
    public User register(RegisterForm form) {
        Role role = roleRepository.findByName(form.getRole())
                .orElseThrow(() -> new IllegalStateException(
                        "Role not found in database: " + form.getRole()
                                + ". Did you run sql/02_auth_tables.sql?"));

        User user = new User();
        user.setFullName(form.getFullName().trim());
        user.setEmail(form.getEmail().trim().toLowerCase());
        user.setPhone(form.getPhone().trim());
        user.setPasswordHash(passwordEncoder.encode(form.getPassword())); // never store plain passwords
        user.setRole(role);
        user.setEnabled(true);
        return userRepository.save(user);
    }
}
