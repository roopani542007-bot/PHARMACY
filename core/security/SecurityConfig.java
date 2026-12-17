package com.pharmacy.core.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

/**
 * The security rules of the whole application.
 * These rules are enforced on the SERVER, so typing a forbidden URL
 * in the browser does not work even if the menu button is hidden.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   RoleRedirectSuccessHandler successHandler) throws Exception {
        http
            .authorizeHttpRequests(auth -> auth
                // Public pages
                .requestMatchers("/", "/login", "/register", "/error/**", "/error",
                                 "/css/**", "/js/**", "/images/**").permitAll()
                .requestMatchers("/customer/**").hasRole("CUSTOMER")

                // Pharmacy staff portal. ORDER MATTERS: the most specific rules come first.
                // 1. Pages that CHANGE inventory: pharmacist and inventory manager
                .requestMatchers("/pharmacist/medicines/**", "/pharmacist/stock-entry/**",
                                 "/pharmacist/sharing/**", "/pharmacist/stock-counts/**")
                        .hasAnyRole("PHARMACIST", "INVENTORY_MANAGER")
                // Recording an investigation of a discrepancy changes data: pharmacist and inventory manager.
                // (Everyone in the staff portal may READ discrepancies. Only the OWNER approves, see /owner/**.)
                .requestMatchers(HttpMethod.POST, "/pharmacist/discrepancies/**")
                        .hasAnyRole("PHARMACIST", "INVENTORY_MANAGER")
                // Writing expired stock off changes inventory: pharmacist and inventory manager (viewing is open to all staff)
                .requestMatchers(HttpMethod.POST, "/pharmacist/expiry/**")
                        .hasAnyRole("PHARMACIST", "INVENTORY_MANAGER")
                // The audit trail of a large pharmacy is read by the auditor
                .requestMatchers("/pharmacist/audit-logs/**").hasRole("AUDITOR")
                // 2. Prescriptions, customer orders (incl. delivery assignment), billing, counter POS and walk-in customers: the PHARMACIST only
                .requestMatchers("/pharmacist/prescriptions/**", "/pharmacist/orders/**", "/pharmacist/sales/**",
                                 "/pharmacist/pos/**", "/pharmacist/walk-in-customers/**")
                        .hasRole("PHARMACIST")
                // 3. Creating and changing purchase orders: pharmacist and procurement officer
                .requestMatchers("/pharmacist/purchasing/**")
                        .hasAnyRole("PHARMACIST", "PROCUREMENT_OFFICER")
                // 4. Receiving purchased stock into the inventory: pharmacist and inventory manager
                .requestMatchers("/pharmacist/receiving/**")
                        .hasAnyRole("PHARMACIST", "INVENTORY_MANAGER")
                // 5. Everything else in the staff portal (dashboard, read-only pages, purchases view, suppliers)
                .requestMatchers("/pharmacist/**").hasAnyRole(
                        "PHARMACIST", "INVENTORY_MANAGER", "PROCUREMENT_OFFICER", "AUDITOR")

                .requestMatchers("/owner/**").hasRole("OWNER")
                .requestMatchers("/supplier/**").hasRole("SUPPLIER")
                .requestMatchers("/delivery/**").hasRole("DELIVERY_PARTNER")
                .requestMatchers("/api/health/**").hasRole("OWNER")
                // /files/** (prescriptions, invoices) needs a login; each controller checks WHO may open each file
                .anyRequest().authenticated()
            )
            .formLogin(form -> form
                .loginPage("/login")
                .loginProcessingUrl("/login")
                .usernameParameter("email")
                .passwordParameter("password")
                .successHandler(successHandler)
                .failureUrl("/login?error")
                .permitAll()
            )
            .logout(logout -> logout
                .logoutUrl("/logout")
                .logoutSuccessUrl("/login?logout")
                .invalidateHttpSession(true)
                .deleteCookies("JSESSIONID")
            );

        return http.build();
    }
}
