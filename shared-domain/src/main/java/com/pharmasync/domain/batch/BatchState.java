package com.pharmasync.domain.batch;

import java.util.EnumSet;
import java.util.Set;

/**
 * State pattern modeling lifecycle states and legal transitions for a medicine stock batch.
 */
public enum BatchState {

    ACTIVE {
        @Override
        public boolean canSell() {
            return true;
        }

        @Override
        public Set<BatchState> allowedTransitions() {
            return EnumSet.of(QUARANTINED, RECALLED, EXPIRED);
        }
    },
    QUARANTINED {
        @Override
        public boolean canSell() {
            return false;
        }

        @Override
        public Set<BatchState> allowedTransitions() {
            return EnumSet.of(ACTIVE, RECALLED, EXPIRED);
        }
    },
    EXPIRED {
        @Override
        public boolean canSell() {
            return false;
        }

        @Override
        public Set<BatchState> allowedTransitions() {
            return EnumSet.of(RECALLED);
        }
    },
    RECALLED {
        @Override
        public boolean canSell() {
            return false;
        }

        @Override
        public Set<BatchState> allowedTransitions() {
            return EnumSet.noneOf(BatchState.class);
        }
    };

    public abstract boolean canSell();

    public abstract Set<BatchState> allowedTransitions();

    public boolean canTransitionTo(BatchState next) {
        if (next == null) {
            return false;
        }
        return this == next || allowedTransitions().contains(next);
    }

    public BatchState transitionTo(BatchState next) {
        if (next == null) {
            throw new InvalidBatchStateTransitionException("Target BatchState must not be null");
        }
        if (this == next) {
            return this;
        }
        if (!allowedTransitions().contains(next)) {
            throw new InvalidBatchStateTransitionException(
                    "Invalid batch state transition from " + this + " to " + next);
        }
        return next;
    }
}
