package com.moulberry.flashback.serialization;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import org.joml.Quaterniond;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JomlTypeAdaptersTest {

    private static final Gson GSON = new GsonBuilder()
        .registerTypeAdapter(Vector3f.class, new Vector3fTypeAdapater())
        .registerTypeAdapter(Vector3d.class, new Vector3dTypeAdapater())
        .registerTypeAdapter(Quaternionf.class, new QuaternionfTypeAdapater())
        .registerTypeAdapter(Quaterniond.class, new QuaterniondTypeAdapater())
        .create();

    private static void assertRoundTrips(String expectedJson, Object value) {
        assertEquals(expectedJson, GSON.toJson(value));
        assertEquals(value, GSON.fromJson(expectedJson, value.getClass()));
    }

    @Test
    void serializesAsArraysAndBack() {
        assertRoundTrips("[1.5,-2.0,3.25]", new Vector3f(1.5f, -2.0f, 3.25f));
        assertRoundTrips("[0.1,-2.0,3.0000000123E7]", new Vector3d(0.1, -2.0, 30000000.123));
        assertRoundTrips("[0.1,0.2,0.3,0.9]", new Quaternionf(0.1f, 0.2f, 0.3f, 0.9f));
        assertRoundTrips("[0.1,0.2,0.3,0.9]", new Quaterniond(0.1, 0.2, 0.3, 0.9));
    }

    @ParameterizedTest
    @ValueSource(strings = {"[]", "[1,2]", "[1,2,3,4]"})
    void vectorsRejectWrongLength(String json) {
        assertThrows(JsonSyntaxException.class, () -> GSON.fromJson(json, Vector3f.class));
        assertThrows(JsonSyntaxException.class, () -> GSON.fromJson(json, Vector3d.class));
    }

    @ParameterizedTest
    @ValueSource(strings = {"[]", "[1,2,3]", "[1,2,3,4,5]"})
    void quaternionsRejectWrongLength(String json) {
        assertThrows(JsonSyntaxException.class, () -> GSON.fromJson(json, Quaternionf.class));
        assertThrows(JsonSyntaxException.class, () -> GSON.fromJson(json, Quaterniond.class));
    }

}
