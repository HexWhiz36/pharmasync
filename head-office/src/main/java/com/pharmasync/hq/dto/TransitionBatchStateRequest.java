package com.pharmasync.hq.dto;

import com.pharmasync.domain.batch.BatchState;
import jakarta.validation.constraints.NotNull;

public record TransitionBatchStateRequest(
        @NotNull BatchState targetState
) {
}
