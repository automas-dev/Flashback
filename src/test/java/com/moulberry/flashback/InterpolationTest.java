package com.moulberry.flashback;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class InterpolationTest {

    @Test
    void linearInterpolatesBetweenEndpoints() {
        assertEquals(10.0, Interpolation.linear(10.0, 20.0, 0.0));
        assertEquals(12.5, Interpolation.linear(10.0, 20.0, 0.25));
        assertEquals(20.0, Interpolation.linear(10.0, 20.0, 1.0));
        assertEquals(12.5f, Interpolation.linear(10.0f, 20.0f, 0.25f));
    }

    @Test
    void linearExtrapolatesOutsideRange() {
        assertEquals(30.0, Interpolation.linear(10.0, 20.0, 2.0));
        assertEquals(0.0, Interpolation.linear(10.0, 20.0, -1.0));
    }

    @Test
    void linearAngleWithoutWrapping() {
        assertEquals(45.0f, Interpolation.linearAngle(0.0f, 90.0f, 0.5f));
        assertEquals(45.0, Interpolation.linearAngle(0.0, 90.0, 0.5));
    }

    @Test
    void linearAngleTakesShortestPathAcrossWrap() {
        // The result is relative to `from` and isn't itself wrapped
        assertEquals(185.0f, Interpolation.linearAngle(170.0f, -170.0f, 0.75f));
        assertEquals(185.0, Interpolation.linearAngle(170.0, -170.0, 0.75));
        assertEquals(-185.0f, Interpolation.linearAngle(-170.0f, 170.0f, 0.75f));
        assertEquals(-185.0, Interpolation.linearAngle(-170.0, 170.0, 0.75));
    }

    @Test
    void linearAngleLimitsExtrapolationToHalfTurn() {
        assertEquals(180.0f, Interpolation.linearAngle(0.0f, 90.0f, 3.0f));
        assertEquals(-180.0, Interpolation.linearAngle(0.0, 90.0, -3.0));
    }

}
