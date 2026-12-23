package com.moulberry.flashback.keyframe.change;

import com.moulberry.flashback.Utils;
import com.moulberry.flashback.keyframe.handler.KeyframeHandler;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class KeyframeChangeTest {

    private record ValueChange(double value) implements KeyframeChange {
        @Override
        public void apply(KeyframeHandler keyframeHandler) {}

        @Override
        public KeyframeChange interpolate(KeyframeChange to, double amount) {
            return new ValueChange(this.value + (((ValueChange) to).value - this.value) * amount);
        }
    }

    @Test
    void interpolateSafeHandlesNullAndIdentical() {
        KeyframeChange change = new ValueChange(1);
        assertNull(KeyframeChange.interpolateSafe(null, null, 0.5));
        assertSame(change, KeyframeChange.interpolateSafe(change, null, 0.9));
        assertSame(change, KeyframeChange.interpolateSafe(null, change, 0.1));
        assertSame(change, KeyframeChange.interpolateSafe(change, change, 0.5));
    }

    @Test
    void interpolateSafeInterpolatesSameType() {
        assertEquals(new ValueChange(2.5), KeyframeChange.interpolateSafe(new ValueChange(0), new ValueChange(10), 0.25));
    }

    @Test
    void interpolateSafeSwitchesHalfwayBetweenDifferentTypes() {
        KeyframeChange from = new ValueChange(1);
        KeyframeChange to = new KeyframeChangeFov(70);
        assertSame(from, KeyframeChange.interpolateSafe(from, to, 0.49));
        assertSame(to, KeyframeChange.interpolateSafe(from, to, 0.5));
    }

    private static float interpolateFov(KeyframeChangeFov from, KeyframeChangeFov to, double amount) {
        return assertInstanceOf(KeyframeChangeFov.class, from.interpolate(to, amount)).fov();
    }

    @Test
    void fovInterpolatesInFocalLengthSpace() {
        KeyframeChangeFov from = new KeyframeChangeFov(30);
        KeyframeChangeFov to = new KeyframeChangeFov(90);

        assertEquals(30f, interpolateFov(from, to, 0), 1e-3f);
        assertEquals(90f, interpolateFov(from, to, 1), 1e-3f);

        float middle = interpolateFov(from, to, 0.5);
        float expectedFocalLength = (Utils.fovToFocalLength(30) + Utils.fovToFocalLength(90)) / 2;
        assertEquals(expectedFocalLength, Utils.fovToFocalLength(middle), 1e-4f);
    }

}
