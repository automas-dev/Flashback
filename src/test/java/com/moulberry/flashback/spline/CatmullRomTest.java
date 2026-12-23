package com.moulberry.flashback.spline;

import net.minecraft.util.Mth;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CatmullRomTest {

    private static void assertVectorEquals(Vector3d expected, Vector3d actual) {
        assertTrue(expected.equals(actual, 1e-6), "expected " + expected + " but was " + actual);
    }

    @Test
    void valuePassesThroughMiddlePoints() {
        assertEquals(7.0f, CatmullRom.value(3, 7, -2, 10, 5, 12, 30, 0.0f), 1e-4f);
        assertEquals(-2.0f, CatmullRom.value(3, 7, -2, 10, 5, 12, 30, 1.0f), 1e-4f);
    }

    @ParameterizedTest
    @ValueSource(floats = {0.0f, 0.25f, 0.5f, 1.0f})
    void evenlySpacedValuesAreLinear(float amount) {
        assertEquals(1.0f + amount, CatmullRom.value(0, 1, 2, 3, 1, 2, 3, amount), 1e-5f);
    }

    @Test
    void constantValueStaysConstant() {
        assertEquals(4.0f, CatmullRom.value(4, 4, 4, 4, 1, 2, 3, 0.3f));
    }

    @Test
    void positionPassesThroughMiddlePoints() {
        Vector3d p0 = new Vector3d(0, 0, 0);
        Vector3d p1 = new Vector3d(5, 2, -3);
        Vector3d p2 = new Vector3d(8, 10, 4);
        Vector3d p3 = new Vector3d(-1, 6, 20);

        assertVectorEquals(new Vector3d(5, 2, -3), CatmullRom.position(p0, p1, p2, p3, 5, 12, 30, 0.0f));
        assertVectorEquals(new Vector3d(8, 10, 4), CatmullRom.position(p0, p1, p2, p3, 5, 12, 30, 1.0f));

        // Inputs aren't modified
        assertEquals(new Vector3d(0, 0, 0), p0);
        assertEquals(new Vector3d(5, 2, -3), p1);
        assertEquals(new Vector3d(8, 10, 4), p2);
        assertEquals(new Vector3d(-1, 6, 20), p3);
    }

    @Test
    void evenlySpacedPositionsAreLinear() {
        Vector3d result = CatmullRom.position(new Vector3d(0, 0, 0), new Vector3d(1, 2, 3),
            new Vector3d(2, 4, 6), new Vector3d(3, 6, 9), 1, 2, 3, 0.5f);
        assertVectorEquals(new Vector3d(1.5, 3, 4.5), result);
    }

    @Test
    void stationaryPositionReturnsCopy() {
        Vector3d p1 = new Vector3d(1, 2, 3);
        Vector3d result = CatmullRom.position(new Vector3d(p1), p1, new Vector3d(p1), new Vector3d(p1), 1, 2, 3, 0.5f);
        assertEquals(p1, result);
        assertNotSame(p1, result);
    }

    @Test
    void degreesPassesThroughMiddlePoints() {
        assertEquals(40.0f, Mth.wrapDegrees(CatmullRom.degrees(10, 40, -30, 90, 5, 12, 30, 0.0f)), 1e-3f);
        assertEquals(-30.0f, Mth.wrapDegrees(CatmullRom.degrees(10, 40, -30, 90, 5, 12, 30, 1.0f)), 1e-3f);
    }

    @Test
    void degreesTakesShortestPathAcrossWrap() {
        // 150 -> 170 -> 190 -> 210
        assertEquals(175.0f, Mth.wrapDegrees(CatmullRom.degrees(150, 170, -170, -150, 1, 2, 3, 0.25f)), 1e-3f);
        assertEquals(-175.0f, Mth.wrapDegrees(CatmullRom.degrees(150, 170, -170, -150, 1, 2, 3, 0.75f)), 1e-3f);
    }

}
