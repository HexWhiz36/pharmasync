package com.pharmasync.hq.service;

import com.pharmasync.domain.batch.BatchState;
import com.pharmasync.hq.domain.BranchEntity;
import com.pharmasync.hq.domain.BranchTransferEntity;
import com.pharmasync.hq.domain.HqBatchEntity;
import com.pharmasync.hq.dto.DispatchTransferRequest;
import com.pharmasync.hq.dto.ReceiveTransferRequest;
import com.pharmasync.hq.dto.TransferResponse;
import com.pharmasync.hq.repository.BranchRepository;
import com.pharmasync.hq.repository.BranchTransferRepository;
import com.pharmasync.hq.repository.HqBatchRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

@Service
public class TransferService {

    private final BranchTransferRepository transferRepository;
    private final HqBatchRepository batchRepository;
    private final BranchRepository branchRepository;
    private final HqClockService clockService;
    private final Clock clock;

    public TransferService(
            BranchTransferRepository transferRepository,
            HqBatchRepository batchRepository,
            BranchRepository branchRepository,
            HqClockService clockService,
            Clock clock
    ) {
        this.transferRepository = transferRepository;
        this.batchRepository = batchRepository;
        this.branchRepository = branchRepository;
        this.clockService = clockService;
        this.clock = clock;
    }

    @Transactional
    public TransferResponse dispatch(DispatchTransferRequest request) {
        if (request.sourceBranchId().equals(request.targetBranchId())) {
            throw new IllegalArgumentException("Source and target branches must differ");
        }
        BranchEntity sourceBranch = branchRepository.findById(request.sourceBranchId())
                .orElseThrow(() -> new ResourceNotFoundException("Source branch not found: " + request.sourceBranchId()));
        branchRepository.findById(request.targetBranchId())
                .orElseThrow(() -> new ResourceNotFoundException("Target branch not found: " + request.targetBranchId()));

        HqBatchEntity sourceBatch = batchRepository.findById(request.batchId())
                .orElseThrow(() -> new ResourceNotFoundException("Batch not found: " + request.batchId()));

        if (!sourceBatch.getBranch().getBranchId().equals(sourceBranch.getBranchId())) {
            throw new IllegalArgumentException("Batch does not belong to source branch: " + sourceBranch.getBranchId());
        }
        if (!sourceBatch.getState().canSell()) {
            throw new IllegalStateException("Cannot transfer batch in state: " + sourceBatch.getState());
        }
        if (sourceBatch.getQuantityOnHand() < request.dispatchedQty()) {
            throw new IllegalArgumentException("Insufficient stock in source batch for transfer");
        }

        sourceBatch.setQuantityOnHand(sourceBatch.getQuantityOnHand() - request.dispatchedQty());
        long nextClock = clockService.nextClock();
        sourceBatch.setVersionClock(nextClock);
        batchRepository.save(sourceBatch);

        Instant now = clock.instant();
        BranchTransferEntity transfer = new BranchTransferEntity(
                UUID.randomUUID(),
                request.sourceBranchId(),
                request.targetBranchId(),
                sourceBatch.getId(),
                sourceBatch.getMedicine().getId(),
                request.dispatchedQty(),
                now,
                nextClock
        );
        transferRepository.save(transfer);
        return toResponse(transfer);
    }

    @Transactional
    public TransferResponse markInTransit(UUID transferId) {
        BranchTransferEntity transfer = transferRepository.findById(transferId)
                .orElseThrow(() -> new ResourceNotFoundException("Transfer not found: " + transferId));
        transfer.markInTransit(clockService.nextClock());
        transferRepository.save(transfer);
        return toResponse(transfer);
    }

    @Transactional
    public TransferResponse receive(UUID transferId, ReceiveTransferRequest request) {
        BranchTransferEntity transfer = transferRepository.findById(transferId)
                .orElseThrow(() -> new ResourceNotFoundException("Transfer not found: " + transferId));

        long nextClock = clockService.nextClock();
        Instant now = clock.instant();
        transfer.receive(request.receivedQty(), now, nextClock);
        transferRepository.save(transfer);

        HqBatchEntity sourceBatch = batchRepository.findById(transfer.getBatchId())
                .orElseThrow(() -> new ResourceNotFoundException("Source batch not found: " + transfer.getBatchId()));
        BranchEntity targetBranch = branchRepository.findById(transfer.getTargetBranchId())
                .orElseThrow(() -> new ResourceNotFoundException("Target branch not found: " + transfer.getTargetBranchId()));

        HqBatchEntity targetBatch = batchRepository.findByBranchBranchIdAndMedicineIdAndBatchNumber(
                        targetBranch.getBranchId(), sourceBatch.getMedicine().getId(), sourceBatch.getBatchNumber())
                .orElseGet(() -> new HqBatchEntity(
                        UUID.randomUUID(),
                        sourceBatch.getMedicine(),
                        targetBranch,
                        sourceBatch.getBatchNumber(),
                        sourceBatch.getExpiryDate(),
                        BatchState.ACTIVE,
                        0,
                        sourceBatch.getUnitCost(),
                        nextClock
                ));
        targetBatch.setQuantityOnHand(targetBatch.getQuantityOnHand() + request.receivedQty());
        targetBatch.setVersionClock(nextClock);
        batchRepository.save(targetBatch);

        return toResponse(transfer);
    }

    @Transactional(readOnly = true)
    public Page<TransferResponse> listTransfers(Pageable pageable) {
        return transferRepository.findAll(pageable).map(this::toResponse);
    }

    public TransferResponse toResponse(BranchTransferEntity t) {
        return new TransferResponse(
                t.getId(),
                t.getSourceBranchId(),
                t.getTargetBranchId(),
                t.getBatchId(),
                t.getMedicineId(),
                t.getDispatchedQty(),
                t.getReceivedQty(),
                t.getDiscrepancyQty(),
                t.isDiscrepancyFlagged(),
                t.getStatus(),
                t.getDispatchedAt(),
                t.getReceivedAt()
        );
    }
}
