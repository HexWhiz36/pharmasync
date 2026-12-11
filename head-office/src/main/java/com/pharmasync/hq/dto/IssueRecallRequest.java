package com.pharmasync.hq.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record IssueRecallRequest(
        @NotNull UUID batchId,
        @NotBlank String reason,
        @NotBlank String issuedBy
) {
}
