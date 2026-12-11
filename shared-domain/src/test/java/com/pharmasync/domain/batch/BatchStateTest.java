package com.pharmasync.domain.batch;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BatchStateTest {

    @Test
    void shouldAllowSellOnlyWhenActive() {
        assertThat(BatchState.ACTIVE.canSell()).isTrue();
        assertThat(BatchState.QUARANTINED.canSell()).isFalse();
        assertThat(BatchState.EXPIRED.canSell()).isFalse();
        assertThat(BatchState.RECALLED.canSell()).isFalse();
    }

    @Test
    void shouldEnforceValidStateTransitions() {
        assertThat(BatchState.ACTIVE.transitionTo(BatchState.QUARANTINED)).isEqualTo(BatchState.QUARANTINED);
        assertThat(BatchState.QUARANTINED.transitionTo(BatchState.ACTIVE)).isEqualTo(BatchState.ACTIVE);
        assertThat(BatchState.ACTIVE.transitionTo(BatchState.EXPIRED)).isEqualTo(BatchState.EXPIRED);
        assertThat(BatchState.EXPIRED.transitionTo(BatchState.RECALLED)).isEqualTo(BatchState.RECALLED);

        assertThatThrownBy(() -> BatchState.EXPIRED.transitionTo(BatchState.ACTIVE))
                .isInstanceOf(InvalidBatchStateTransitionException.class);
        assertThatThrownBy(() -> BatchState.RECALLED.transitionTo(BatchState.ACTIVE))
                .isInstanceOf(InvalidBatchStateTransitionException.class);
    }
}
