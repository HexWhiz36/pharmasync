package com.pharmasync.domain.sync;

import java.util.List;

public record ConflictResolutionResult(
        boolean accepted,
        List<DetectedConflict> conflicts,
        boolean priceVarianceLogged,
        boolean stockCountTaskRequired,
        boolean recallAuditFlagged
) {
}
