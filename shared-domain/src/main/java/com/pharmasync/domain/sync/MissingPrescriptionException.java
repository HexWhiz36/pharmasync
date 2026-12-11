package com.pharmasync.domain.sync;

public class MissingPrescriptionException extends RuntimeException {
    public MissingPrescriptionException(String message) {
        super(message);
    }
}
