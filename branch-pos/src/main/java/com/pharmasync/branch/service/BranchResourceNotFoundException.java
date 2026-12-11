package com.pharmasync.branch.service;

public class BranchResourceNotFoundException extends RuntimeException {
    public BranchResourceNotFoundException(String message) {
        super(message);
    }
}
