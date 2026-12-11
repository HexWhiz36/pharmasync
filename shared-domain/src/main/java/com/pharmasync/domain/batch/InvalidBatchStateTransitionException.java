package com.pharmasync.domain.batch;

public class InvalidBatchStateTransitionException extends RuntimeException {
    public InvalidBatchStateTransitionException(String message) {
        super(message);
    }
}
