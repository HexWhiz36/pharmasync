package com.pharmasync.hq.controller;

import com.pharmasync.hq.dto.DispatchTransferRequest;
import com.pharmasync.hq.dto.ReceiveTransferRequest;
import com.pharmasync.hq.dto.TransferResponse;
import com.pharmasync.hq.service.TransferService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/transfers")
@Tag(name = "Transfers", description = "Branch-to-branch stock transfers and receipt discrepancy checks")
public class TransferController {

    private final TransferService transferService;

    public TransferController(TransferService transferService) {
        this.transferService = transferService;
    }

    @GetMapping
    @Operation(summary = "List branch transfers (paginated)")
    public Page<TransferResponse> listTransfers(@ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return transferService.listTransfers(pageable);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Dispatch stock transfer from source branch to target branch")
    public TransferResponse dispatch(@Valid @RequestBody DispatchTransferRequest request) {
        return transferService.dispatch(request);
    }

    @PostMapping("/{transferId}/in-transit")
    @Operation(summary = "Mark dispatched transfer as IN_TRANSIT")
    public TransferResponse markInTransit(@PathVariable UUID transferId) {
        return transferService.markInTransit(transferId);
    }

    @PostMapping("/{transferId}/receive")
    @Operation(summary = "Receive transfer at target branch and flag any quantity discrepancy")
    public TransferResponse receive(
            @PathVariable UUID transferId,
            @Valid @RequestBody ReceiveTransferRequest request
    ) {
        return transferService.receive(transferId, request);
    }
}
