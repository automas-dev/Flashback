package com.moulberry.flashback;

import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith(MinecraftBootstrap.class)
class UtilsTest {

    @Test
    void fillFilenameTemplateReplacesEveryVariable() {
        LocalDateTime dateTime = LocalDateTime.of(2026, 12, 23, 9, 5, 7, 123_000_000);
        assertEquals("2026-12-23 09:05:07 MyReplay Intro 3",
            Utils.fillFilenameTemplate("%date% %time% %replay% %scene% %seq%", dateTime, "MyReplay", "Intro", 3));
    }

    @Test
    void fillFilenameTemplateUsesGivenSceneEverywhere() {
        LocalDateTime dateTime = LocalDateTime.of(2026, 1, 1, 0, 0);
        assertEquals("Outro-Outro", Utils.fillFilenameTemplate("%scene%-%scene%", dateTime, "r", "Outro", 1));
        assertEquals("plain", Utils.fillFilenameTemplate("plain", dateTime, "r", "Outro", 1));
    }

    @ParameterizedTest
    @CsvSource({
        "4, 5, 10, 2, LEFT",
        "6, 5, 10, 2, LEFT",
        "9, 5, 10, 2, RIGHT",
        "7.5, 5, 10, 2, NONE",
        "7, 5, 10, 2, LEFT", // threshold is inclusive
        "5, 5, 6, 2, LEFT",
        "6, 5, 6, 2, RIGHT",
    })
    void findClosest(float position, float left, float right, float threshold, Utils.ClosestElement expected) {
        assertEquals(expected, Utils.findClosest(position, left, right, threshold));
    }

    @Test
    void chooseClosestReturnsMatchingElement() {
        assertEquals("left", Utils.chooseClosest(6, 5, "left", 10, "right", 2));
        assertEquals("right", Utils.chooseClosest(9, 5, "left", 10, "right", 2));
        assertNull(Utils.chooseClosest(7.5f, 5, "left", 10, "right", 2));
    }

    @Test
    void chooseClosestHandlesMissingElements() {
        assertEquals("right", Utils.chooseClosest(9, 9, null, 10, "right", 2));
        assertNull(Utils.chooseClosest(5, 5, null, 10, "right", 2));
        assertEquals("left", Utils.chooseClosest(6, 5, "left", 6, null, 2));
        assertNull(Utils.chooseClosest(10, 5, "left", 10, null, 2));
        assertNull(Utils.chooseClosest(5, 5, null, 5, null, 2));
    }

    @Test
    void fovToFocalLength() {
        assertEquals(1.0f, Utils.fovToFocalLength(90.0f), 1e-6f);
        assertEquals(90.0f, Utils.focalLengthToFov(1.0f), 1e-4f);
        assertTrue(Utils.fovToFocalLength(30.0f) > Utils.fovToFocalLength(70.0f));
    }

    @ParameterizedTest
    @ValueSource(floats = {1.0f, 30.0f, 70.0f, 110.0f})
    void fovRoundTripsThroughFocalLength(float fov) {
        assertEquals(fov, Utils.focalLengthToFov(Utils.fovToFocalLength(fov)), 1e-3f);
    }

    @ParameterizedTest
    @CsvSource({
        "'', 0",
        "abc, 0",
        "7t, 7",
        "3s, 60",
        "1.5s, 30",
        "2m, 2400",
        "1h, 72000",
        "1h2m3s4t, 74464",
        "10m30s, 12600",
        "5, 100",
        "1m30, 1800",
    })
    void stringToTime(String string, int expectedTicks) {
        assertEquals(expectedTicks, Utils.stringToTime(string));
    }

    @ParameterizedTest
    @CsvSource({
        "-5, 0s",
        "0, 0s",
        "7, 7t",
        "20, 1s",
        "30, 1.5s",
        "1200, 1m",
        "1205, 1m5t",
        "72000, 1h",
        "73230, 1h1m1.5s",
    })
    void timeInTicksToString(int ticks, String expected) {
        assertEquals(expected, Utils.timeInTicksToString(ticks));
    }

    @Test
    void ticksRoundTripThroughString() {
        for (int ticks = 0; ticks <= 80000; ticks++) {
            String string = Utils.timeInTicksToString(ticks);
            assertEquals(ticks, Utils.stringToTime(string), string);
        }
    }

    @ParameterizedTest
    @CsvSource({
        "-5, 0s",
        "0, 0s",
        "59, 59s",
        "60, 1m",
        "3600, 1h",
        "3661, 1h1m1s",
    })
    void timeInSecondsToString(int seconds, String expected) {
        assertEquals(expected, Utils.timeInSecondsToString(seconds));
    }

    @Test
    void emptyComponents() {
        assertTrue(Utils.isComponentEmpty(CommonComponents.EMPTY));
        assertTrue(Utils.isComponentEmpty(Component.empty()));
        assertTrue(Utils.isComponentEmpty(Component.literal("")));
        assertTrue(Utils.isComponentEmpty(Component.literal("\u00a7a\u00a7l")));
        assertTrue(Utils.isComponentEmpty(Component.empty().append(Component.literal(""))));
    }

    @Test
    void nonEmptyComponents() {
        assertFalse(Utils.isComponentEmpty(Component.literal("text")));
        assertFalse(Utils.isComponentEmpty(Component.literal(" ")));
        assertFalse(Utils.isComponentEmpty(Component.empty().append(Component.literal("text"))));
        assertFalse(Utils.isComponentEmpty(Component.translatable("some.key")));
    }

}
