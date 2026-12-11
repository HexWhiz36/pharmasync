package com.pharmasync.hq.service;

import com.pharmasync.hq.domain.BranchEntity;
import com.pharmasync.hq.domain.BranchSyncOutboxAlertEntity;
import com.pharmasync.hq.domain.PriceChangedEvent;
import com.pharmasync.hq.domain.RecallIssuedEvent;
import com.pharmasync.hq.repository.BranchRepository;
import com.pharmasync.hq.repository.BranchSyncOutboxAlertRepository;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Observer pattern listener reacting to HQ domain events (PriceChangedEvent, RecallIssuedEvent)
 * to queue branch sync alerts and emit metrics.
 */
@Component
public class HqDomainEventListener {

    private static final Logger log = LoggerFactory.getLogger(HqDomainEventListener.class);

    private final BranchRepository branchRepository;
    private final BranchSyncOutboxAlertRepository alertRepository;
    private final MeterRegistry meterRegistry;
    private final Clock clock;

    public HqDomainEventListener(
            BranchRepository branchRepository,
            BranchSyncOutboxAlertRepository alertRepository,
            MeterRegistry meterRegistry,
            Clock clock
    ) {
        this.branchRepository = branchRepository;
        this.alertRepository = alertRepository;
        this.meterRegistry = meterRegistry;
        this.clock = clock;
    }

    @EventListener
    @Transactional
    public void onPriceChanged(PriceChangedEvent event) {
        List<BranchEntity> branches = branchRepository.findByRegionCode(event.regionCode());
        Instant now = clock.instant();
        for (BranchEntity branch : branches) {
            alertRepository.save(new BranchSyncOutboxAlertEntity(
                    UUID.randomUUID(),
                    "PRICE_CHANGED",
                    branch.getBranchId(),
                    event.medicineId(),
                    "SKU " + event.sku() + " price updated to " + event.newUnitPrice()
                            + " (region=" + event.regionCode() + ", clock=" + event.versionClock() + ")",
                    now
            ));
        }
        meterRegistry.counter("pharmasync.hq.events.price_changed").increment();
        log.info("Queued price change sync alerts for {} branches in region {} for SKU {}",
                branches.size(), event.regionCode(), event.sku());
    }

    @EventListener
    @Transactional
    public void onRecallIssued(RecallIssuedEvent event) {
        List<BranchEntity> branches = branchRepository.findAll();
        Instant now = clock.instant();
        for (BranchEntity branch : branches) {
            alertRepository.save(new BranchSyncOutboxAlertEntity(
                    UUID.randomUUID(),
                    "RECALL_ISSUED",
                    branch.getBranchId(),
                    event.recallId(),
                    "Batch " + event.batchNumber() + " recalled: " + event.reason()
                            + " (clock=" + event.versionClock() + ")",
                    now
            ));
        }
        meterRegistry.counter("pharmasync.hq.events.recall_issued").increment();
        log.warn("Queued recall alerts for {} branches on batch {} (recallId={})",
                branches.size(), event.batchNumber(), event.recallId());
    }
}
