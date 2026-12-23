package com.moulberry.flashback.keyframe.interpolation;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SidedInterpolationTypeTest {

    @ParameterizedTest
    @CsvSource({
        // left, right, amount, expected
        "LINEAR, LINEAR, 0.25, 0.25",
        "LINEAR, EASE, 0.5, 0.875",
        "EASE, LINEAR, 0.5, 0.125",
        "EASE, EASE, 0.25, 0.0625",
        "EASE, EASE, 0.5, 0.5",
        "EASE, EASE, 0.75, 0.9375",
        // Smooth and hermite adopt the other side, or linear if both are special
        "SMOOTH, SMOOTH, 0.25, 0.25",
        "SMOOTH, HERMITE, 0.25, 0.25",
        "SMOOTH, EASE, 0.25, 0.0625",
        "EASE, HERMITE, 0.25, 0.0625",
        "HERMITE, LINEAR, 0.25, 0.25",
        "SMOOTH, HOLD, 0.75, 0",
        // Hold only has an effect on the left
        "HOLD, LINEAR, 0.75, 0",
        "HOLD, SMOOTH, 1, 0",
        "LINEAR, HOLD, 0.25, 0.25",
        "EASE, HOLD, 0.25, 0.0625",
    })
    void interpolate(SidedInterpolationType left, SidedInterpolationType right, float amount, float expected) {
        assertEquals(expected, SidedInterpolationType.interpolate(left, right, amount), 1e-6f);
    }

    @Test
    void everyCombinationStartsAtZeroAndEndsAtOneUnlessHeld() {
        for (SidedInterpolationType left : SidedInterpolationType.values()) {
            for (SidedInterpolationType right : SidedInterpolationType.values()) {
                String name = left + " -> " + right;
                boolean held = left == SidedInterpolationType.HOLD || (right == SidedInterpolationType.HOLD
                    && (left == SidedInterpolationType.SMOOTH || left == SidedInterpolationType.HERMITE));
                assertEquals(0.0f, SidedInterpolationType.interpolate(left, right, 0.0f), 1e-6f, name);
                assertEquals(held ? 0.0f : 1.0f, SidedInterpolationType.interpolate(left, right, 1.0f), 1e-6f, name);
            }
        }
    }

}
