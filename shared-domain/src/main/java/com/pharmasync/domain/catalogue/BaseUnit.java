package com.pharmasync.domain.catalogue;

/**
 * Leaf node in the Composite pack hierarchy (e.g., Tablet, Capsule, Vial).
 */
public record BaseUnit(String name) implements PackUnit {

    public BaseUnit {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Base unit name must not be blank");
        }
        name = name.trim();
    }

    @Override
    public int toBaseUnits() {
        return 1;
    }
}
