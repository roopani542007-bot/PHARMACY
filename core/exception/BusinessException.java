package com.pharmacy.core.exception;

/**
 * Thrown when a user does something the business rules do not allow
 * (for example, ordering more than is in stock). The message is shown to the user.
 */
public class BusinessException extends RuntimeException {

    public BusinessException(String message) {
        super(message);
    }
}
