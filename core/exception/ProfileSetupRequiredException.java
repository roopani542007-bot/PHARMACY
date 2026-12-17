package com.pharmacy.core.exception;

/** Thrown when a supplier or delivery partner has not saved their profile yet. They are sent to the profile page. */
public class ProfileSetupRequiredException extends RuntimeException {

    private final String redirectUrl;

    public ProfileSetupRequiredException(String redirectUrl) {
        super("Profile setup required");
        this.redirectUrl = redirectUrl;
    }

    public String getRedirectUrl() {
        return redirectUrl;
    }
}
