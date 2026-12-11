package com.pharmasync.domain.catalogue;

/**
 * Convenience builder and converter for the standard pharmacy Box -> Strip -> BaseUnit hierarchy.
 */
public record PackHierarchy(BaseUnit baseUnit, CompositePack strip, CompositePack box) {

    public PackHierarchy {
        if (baseUnit == null || strip == null || box == null) {
            throw new IllegalArgumentException("All hierarchy tiers must be non-null");
        }
    }

    public static PackHierarchy of(int unitsPerStrip, int stripsPerBox) {
        return of("Tablet", unitsPerStrip, stripsPerBox);
    }

    public static PackHierarchy of(String baseUnitName, int unitsPerStrip, int stripsPerBox) {
        BaseUnit base = new BaseUnit(baseUnitName);
        CompositePack stripPack = new CompositePack("Strip", unitsPerStrip, base);
        CompositePack boxPack = new CompositePack("Box", stripsPerBox, stripPack);
        return new PackHierarchy(base, stripPack, boxPack);
    }

    public PackUnit resolveTier(String tierName) {
        if (tierName == null || tierName.isBlank()) {
            throw new IllegalArgumentException("Pack tier name must not be blank");
        }
        String normalized = tierName.trim().toUpperCase();
        return switch (normalized) {
            case "BOX" -> box;
            case "STRIP" -> strip;
            case "BASE", "UNIT", "TABLET", "CAPSULE" -> baseUnit;
            default -> {
                if (normalized.equalsIgnoreCase(baseUnit.name())) {
                    yield baseUnit;
                }
                throw new IllegalArgumentException("Unknown pack tier: " + tierName);
            }
        };
    }

    public int toBaseUnits(String tierName, int quantity) {
        return resolveTier(tierName).totalBaseUnits(quantity);
    }
}
