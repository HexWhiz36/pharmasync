package com.pharmasync.domain.catalogue;

/**
 * Composite pattern component representing a unit in a medicine's packaging hierarchy
 * (e.g., Tablet -> Strip -> Box).
 */
public sealed interface PackUnit permits BaseUnit, CompositePack {

    String name();

    /**
     * Number of base units (e.g., 1 tablet) contained in one unit of this pack level.
     */
    int toBaseUnits();

    default int totalBaseUnits(int quantity) {
        if (quantity < 0) {
            throw new IllegalArgumentException("Quantity must be non-negative: " + quantity);
        }
        return Math.multiplyExact(quantity, toBaseUnits());
    }

    default double convertTo(int quantity, PackUnit targetUnit) {
        if (targetUnit == null) {
            throw new IllegalArgumentException("Target pack unit must not be null");
        }
        int baseUnits = totalBaseUnits(quantity);
        return (double) baseUnits / targetUnit.toBaseUnits();
    }
}
