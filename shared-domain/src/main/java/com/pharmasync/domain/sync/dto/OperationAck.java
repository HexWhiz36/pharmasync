package com.pharmasync.domain.sync.dto;

import java.util.List;
import java.util.UUID;

public record OperationAck(
        UUID opId,
        long logicalClock,
        boolean accepted,
        boolean duplicate,
        List<String> conflictSummaries
) {
}
