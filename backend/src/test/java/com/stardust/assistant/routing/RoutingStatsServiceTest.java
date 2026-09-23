package com.stardust.assistant.routing;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RoutingStatsServiceTest {

    @Test
    void agreementRatesAreZeroWhenNoComparisons() {
        RoutingStatsDto.AgreementStats a = RoutingStatsService.buildAgreement(0, 0, 0);
        assertEquals(0, a.getCompared());
        assertEquals(0.0, a.getUrgencyRate());
        assertEquals(0.0, a.getActionRate());
    }

    @Test
    void agreementRatesRoundToFourDecimals() {
        RoutingStatsDto.AgreementStats a = RoutingStatsService.buildAgreement(100, 87, 91);
        assertEquals(0.87, a.getUrgencyRate());
        assertEquals(0.91, a.getActionRate());
        assertEquals(87, a.getUrgencyAgree());
        assertEquals(91, a.getActionAgree());
    }
}
