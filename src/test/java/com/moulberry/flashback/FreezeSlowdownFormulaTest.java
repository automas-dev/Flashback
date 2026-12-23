package com.moulberry.flashback;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * getFreezePowerBase caches its result per tick count in a static array,
 * so each test that calls it uses tick counts no other test uses.
 */
class FreezeSlowdownFormulaTest {

    @ParameterizedTest
    @ValueSource(doubles = {0.05, 0.5, 0.95})
    void clientTickGoesFromZeroToOne(double base) {
        assertEquals(0.0, FreezeSlowdownFormula.calculateFreezeClientTick(0, 8, base), 1e-9);
        assertEquals(1.0, FreezeSlowdownFormula.calculateFreezeClientTick(8, 8, base), 1e-9);
    }

    @Test
    void clientTickIncreasesWhileSlowingDown() {
        double lastValue = 0.0;
        double lastStep = Double.POSITIVE_INFINITY;
        for (int tick = 1; tick <= 10; tick++) {
            double value = FreezeSlowdownFormula.calculateFreezeClientTick(tick, 10, 0.5);
            double step = value - lastValue;
            assertTrue(step > 0, "not increasing at tick " + tick);
            assertTrue(step < lastStep, "not slowing down at tick " + tick);
            lastValue = value;
            lastStep = step;
        }
    }

    @ParameterizedTest
    @ValueSource(doubles = {0.5, 3.0, 7.5})
    void derivativeMatchesNumericalDerivative(double tick) {
        double h = 1e-5;
        double numerical = (FreezeSlowdownFormula.calculateFreezeClientTick(tick + h, 8, 0.6)
            - FreezeSlowdownFormula.calculateFreezeClientTick(tick - h, 8, 0.6)) / (2 * h);
        assertEquals(numerical, FreezeSlowdownFormula.calculateFreezeClientTickDerivative(tick, 8, 0.6), 1e-6);
    }

    @Test
    void powerBaseGivesRequestedInitialDerivative() {
        double base = FreezeSlowdownFormula.getFreezePowerBase(5, 1.0);
        assertEquals(1.0, FreezeSlowdownFormula.calculateFreezeClientTickDerivative(0, 5, base), 1e-9);
    }

    @Test
    void powerBaseIsLimitedWhenDerivativeIsUnreachable() {
        assertEquals(0.05, FreezeSlowdownFormula.getFreezePowerBase(6, 1000.0));
        assertEquals(0.95, FreezeSlowdownFormula.getFreezePowerBase(7, 0.0001));
    }

    @Test
    void tickCountsAboveTenAreTreatedAsTen() {
        double base = FreezeSlowdownFormula.getFreezePowerBase(50, 1.0);
        assertEquals(1.0, FreezeSlowdownFormula.calculateFreezeClientTickDerivative(0, 10, base), 1e-9);
    }

}
