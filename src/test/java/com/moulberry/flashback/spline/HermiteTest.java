package com.moulberry.flashback.spline;

import org.joml.Vector3d;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HermiteTest {

    @Test
    void valueFitsPolynomialThroughAllPoints() {
        // Samples of x^2
        Map<Float, Double> samples = new TreeMap<>(Map.of(0f, 0.0, 1f, 1.0, 3f, 9.0));
        assertEquals(0.0, Hermite.value(samples, 0f), 1e-9);
        assertEquals(9.0, Hermite.value(samples, 3f), 1e-9);
        assertEquals(2.25, Hermite.value(samples, 1.5f), 1e-9);
    }

    @Test
    void positionInterpolatesEachAxis() {
        Map<Float, Vector3d> samples = new TreeMap<>(Map.of(
            0f, new Vector3d(0, 0, 5),
            1f, new Vector3d(1, 10, 5),
            2f, new Vector3d(4, 20, 5)
        ));
        Vector3d result = Hermite.position(samples, 1.5f);
        assertTrue(new Vector3d(2.25, 15, 5).equals(result, 1e-9), "was " + result);
    }

    @Test
    void degreesTakesShortestPathAcrossWrap() {
        Map<Float, Double> samples = new TreeMap<>(Map.of(0f, 170.0, 1f, -170.0));
        assertEquals(175.0, Hermite.degrees(samples, 0.25f), 1e-9);
        assertEquals(-175.0, Hermite.degrees(samples, 0.75f), 1e-9);
    }

}
