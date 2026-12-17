package com.pharmacy.core.web;

import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

import com.pharmacy.core.exception.ProfileSetupRequiredException;

/** Sends a user without a saved profile to the profile page instead of showing an error. */
@ControllerAdvice(basePackages = "com.pharmacy")
public class ProfileSetupAdvice {

    @ExceptionHandler(ProfileSetupRequiredException.class)
    public String handle(ProfileSetupRequiredException e) {
        return "redirect:" + e.getRedirectUrl();
    }
}
