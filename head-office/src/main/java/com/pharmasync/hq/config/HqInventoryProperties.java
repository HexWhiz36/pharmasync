package com.pharmasync.hq.config;

import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "pharmasync.hq.inventory")
public class HqInventoryProperties {

    @Min(1)
    private int expiringWithinDays = 90;

    @Min(1)
    private int defaultSafetyStockDays = 7;

    @Min(1)
    private int defaultLeadTimeDays = 5;

    @Min(1)
    private int velocityWindowDays = 30;

    public int getExpiringWithinDays() {
        return expiringWithinDays;
    }

    public void setExpiringWithinDays(int expiringWithinDays) {
        this.expiringWithinDays = expiringWithinDays;
    }

    public int getDefaultSafetyStockDays() {
        return defaultSafetyStockDays;
    }

    public void setDefaultSafetyStockDays(int defaultSafetyStockDays) {
        this.defaultSafetyStockDays = defaultSafetyStockDays;
    }

    public int getDefaultLeadTimeDays() {
        return defaultLeadTimeDays;
    }

    public void setDefaultLeadTimeDays(int defaultLeadTimeDays) {
        this.defaultLeadTimeDays = defaultLeadTimeDays;
    }

    public int getVelocityWindowDays() {
        return velocityWindowDays;
    }

    public void setVelocityWindowDays(int velocityWindowDays) {
        this.velocityWindowDays = velocityWindowDays;
    }
}
