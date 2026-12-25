package com.dodibo.learncore.exception;

import com.dodibo.learncore.handler.BusinessErrorCode;
import lombok.Getter;

/** The code tells the client which field to correct: the email or the username. */
@Getter
public class AccountAlreadyExistsException extends RuntimeException {

    private final BusinessErrorCode code;

    public AccountAlreadyExistsException(BusinessErrorCode code) {
        super(code.getDescription());
        this.code = code;
    }
}
