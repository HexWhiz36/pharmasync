package com.pharmasync.domain.catalogue;

/**
 * Composite node in the PackUnit hierarchy (e.g., Strip of 10 Tablets, Box of 10 Strips).
 */
public record CompositePack(String name, int childCount, PackUnit childUnit) implements PackUnit {

    public CompositePack {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Pack name must not be blank");
        }
        if (childCount <= 0) {
            throw new IllegalArgumentException("Child count must be positive: " + childCount);
        }
        if (childUnit == null) {
            throw new IllegalArgumentException("Child unit must not be null");
        }
        name = name.trim();
    }

    @Override
    public int toBaseUnits() {
        return Math.multiplyExact(childCount, childUnit.toBaseUnits());
    }
}
