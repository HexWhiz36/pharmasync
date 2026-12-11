package com.pharmasync.hq.service;

import com.pharmasync.hq.domain.HqClockSequenceEntity;
import com.pharmasync.hq.repository.HqClockSequenceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class HqClockService {

    private static final String DELTA_SEQ = "HQ_DELTA_CLOCK";

    private final HqClockSequenceRepository sequenceRepository;

    public HqClockService(HqClockSequenceRepository sequenceRepository) {
        this.sequenceRepository = sequenceRepository;
    }

    @Transactional
    public long nextClock() {
        HqClockSequenceEntity seq = sequenceRepository.findBySeqNameForUpdate(DELTA_SEQ)
                .orElseGet(() -> sequenceRepository.save(new HqClockSequenceEntity(DELTA_SEQ, 0L)));
        long next = seq.incrementAndGet();
        sequenceRepository.save(seq);
        return next;
    }

    @Transactional(readOnly = true)
    public long currentClock() {
        return sequenceRepository.findById(DELTA_SEQ)
                .map(HqClockSequenceEntity::getCurrentValue)
                .orElse(0L);
    }
}
