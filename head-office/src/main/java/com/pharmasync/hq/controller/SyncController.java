package com.pharmasync.hq.controller;

import com.pharmasync.domain.sync.dto.SyncBatchRequest;
import com.pharmasync.domain.sync.dto.SyncBatchResponse;
import com.pharmasync.hq.service.SyncReplayService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/sync")
@Tag(name = "Branch Sync", description = "Idempotent resumable sync endpoint for offline branch POS nodes")
public class SyncController {

    private final SyncReplayService syncReplayService;

    public SyncController(SyncReplayService syncReplayService) {
        this.syncReplayService = syncReplayService;
    }

    @PostMapping("/batches")
    @Operation(summary = "Replay branch outbox operations and return HQ catalogue/recall/transfer deltas")
    public SyncBatchResponse syncBatch(
            Authentication authentication,
            @Valid @RequestBody SyncBatchRequest request
    ) {
        return syncReplayService.processSyncBatch(authentication.getName(), request);
    }
}
