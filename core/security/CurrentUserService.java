package com.pharmacy.core.security;

import java.security.Principal;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.pharmacy.auth.entity.User;
import com.pharmacy.auth.repository.UserRepository;

/** Finds the logged-in user. Used by controllers so every request knows WHO and WHICH PHARMACY. */
@Service
public class CurrentUserService {

    private final UserRepository userRepository;

    public CurrentUserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public User getUser(Principal principal) {
        return userRepository.findByEmail(principal.getName())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }

    /** The user must belong to a pharmacy; otherwise they cannot use inventory pages. */
    public User requirePharmacyUser(Principal principal) {
        User user = getUser(principal);
        if (user.getPharmacy() == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Your account is not linked to a pharmacy.");
        }
        return user;
    }

    /** Large-pharmacy-only pages (FEFO, demand prediction, stock reports): small pharmacies get "forbidden". */
    public User requireLargePharmacy(Principal principal) {
        User user = requirePharmacyUser(principal);
        if (user.getPharmacy().getPharmacyType() != com.pharmacy.pharmacy.entity.PharmacyType.LARGE) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This page is only for large pharmacies.");
        }
        return user;
    }
}
