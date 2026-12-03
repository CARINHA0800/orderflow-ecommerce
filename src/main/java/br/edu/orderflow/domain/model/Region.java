package br.edu.orderflow.domain.model;

import java.math.BigDecimal;

public enum Region {
    SUDESTE(new BigDecimal("1.00"), 3, 1),
    SUL(new BigDecimal("1.20"), 5, 2),
    CENTRO_OESTE(new BigDecimal("1.30"), 6, 2),
    NORDESTE(new BigDecimal("1.50"), 8, 3),
    NORTE(new BigDecimal("1.75"), 10, 4);

    private final BigDecimal distanceMultiplier;
    private final int basePacDays;
    private final int baseSedexDays;

    Region(BigDecimal distanceMultiplier, int basePacDays, int baseSedexDays) {
        this.distanceMultiplier = distanceMultiplier;
        this.basePacDays = basePacDays;
        this.baseSedexDays = baseSedexDays;
    }

    public BigDecimal distanceMultiplier() {
        return distanceMultiplier;
    }

    public int basePacDays() {
        return basePacDays;
    }

    public int baseSedexDays() {
        return baseSedexDays;
    }
}
