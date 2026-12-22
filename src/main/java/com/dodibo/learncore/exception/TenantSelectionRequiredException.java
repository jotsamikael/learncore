package com.dodibo.learncore.exception;

import lombok.Getter;

import java.util.Map;

/** The credentials are correct for accounts in several tenants: the user has to choose one. */
@Getter
public class TenantSelectionRequiredException extends RuntimeException {

    /** Value to send back as {@code tenant} -> name to display. */
    private final Map<String, String> tenants;

    public TenantSelectionRequiredException(Map<String, String> tenants) {
        super("This email has accounts in several academies. Choose the one to sign in to.");
        this.tenants = tenants;
    }
}
