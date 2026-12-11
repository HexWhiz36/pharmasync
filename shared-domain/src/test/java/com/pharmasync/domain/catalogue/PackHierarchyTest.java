package com.pharmasync.domain.catalogue;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PackHierarchyTest {

    @Test
    void shouldConvertBoxStripAndTabletHierarchy() {
        PackHierarchy hierarchy = PackHierarchy.of("Tablet", 10, 10);

        assertThat(hierarchy.baseUnit().toBaseUnits()).isEqualTo(1);
        assertThat(hierarchy.strip().toBaseUnits()).isEqualTo(10);
        assertThat(hierarchy.box().toBaseUnits()).isEqualTo(100);

        assertThat(hierarchy.toBaseUnits("BOX", 3)).isEqualTo(300);
        assertThat(hierarchy.toBaseUnits("STRIP", 5)).isEqualTo(50);
        assertThat(hierarchy.toBaseUnits("TABLET", 7)).isEqualTo(7);

        assertThat(hierarchy.box().convertTo(2, hierarchy.strip())).isEqualTo(20.0);
        assertThat(hierarchy.strip().convertTo(5, hierarchy.box())).isEqualTo(0.5);
    }

    @Test
    void shouldRejectInvalidPackConfiguration() {
        assertThatThrownBy(() -> new BaseUnit("  "))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new CompositePack("Strip", 0, new BaseUnit("Tablet")))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
