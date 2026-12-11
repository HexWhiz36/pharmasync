package com.pharmasync.hq.controller;

import com.pharmasync.hq.dto.BatchResponse;
import com.pharmasync.hq.dto.CreateBatchRequest;
import com.pharmasync.hq.dto.TransitionBatchStateRequest;
import com.pharmasync.hq.service.BatchService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/batches")
@Tag(name = "Batches", description = "Batch stock management, state transitions, and expiry reporting")
public class BatchController {

    private final BatchService batchService;

    public BatchController(BatchService batchService) {
        this.batchService = batchService;
    }

    @GetMapping
    @Operation(summary = "List all batches across branches (paginated)")
    public Page<BatchResponse> listBatches(@ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return batchService.listBatches(pageable);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Register a new medicine stock batch for a branch")
    public BatchResponse createBatch(@Valid @RequestBody CreateBatchRequest request) {
        return batchService.createBatch(request);
    }

    @GetMapping("/expiring")
    @Operation(summary = "List batches expiring within N days (default 90)")
    public Page<BatchResponse> listExpiringBatches(
            @RequestParam(required = false) Integer days,
            @ParameterObject @PageableDefault(size = 20) Pageable pageable
    ) {
        return batchService.listExpiringBatches(days, pageable);
    }

    @PatchMapping("/{batchId}/state")
    @Operation(summary = "Transition batch lifecycle state")
    public BatchResponse transitionState(
            @PathVariable UUID batchId,
            @Valid @RequestBody TransitionBatchStateRequest request
    ) {
        return batchService.transitionState(batchId, request.targetState());
    }
}
