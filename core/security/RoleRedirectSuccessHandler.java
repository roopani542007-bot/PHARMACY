package com.pharmacy.core.security;

import java.io.IOException;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** After a successful login, sends each role to its own dashboard. */
@Component
public class RoleRedirectSuccessHandler implements AuthenticationSuccessHandler {

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request,
                                        HttpServletResponse response,
                                        Authentication authentication) throws IOException {

        String target = "/";
        for (GrantedAuthority authority : authentication.getAuthorities()) {
            switch (authority.getAuthority()) {
                case "ROLE_CUSTOMER" -> target = "/customer/dashboard";
                case "ROLE_OWNER" -> target = "/owner/dashboard";
                case "ROLE_SUPPLIER" -> target = "/supplier/dashboard";
                case "ROLE_DELIVERY_PARTNER" -> target = "/delivery/dashboard";
                case "ROLE_PHARMACIST", "ROLE_INVENTORY_MANAGER",
                     "ROLE_PROCUREMENT_OFFICER", "ROLE_AUDITOR" -> target = "/pharmacist/dashboard";
                default -> { }
            }
        }
        response.sendRedirect(request.getContextPath() + target);
    }
}
