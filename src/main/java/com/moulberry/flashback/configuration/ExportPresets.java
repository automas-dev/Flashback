package com.moulberry.flashback.configuration;

import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Named export presets, kept in the order they were first saved.
 */
public class ExportPresets {

    /**
     * Name of the built-in preset that restores the default settings. It isn't stored here and
     * can't be saved over.
     */
    public static final String DEFAULT_NAME = "Default";

    private Map<String, ExportPreset> presets = new LinkedHashMap<>();

    public static boolean isReservedName(String name) {
        return name != null && name.trim().equalsIgnoreCase(DEFAULT_NAME);
    }

    /**
     * Saves the preset under the name, replacing any preset that already has it.
     *
     * @return the trimmed name it was saved as, or null if the name is blank or reserved
     */
    public @Nullable String save(String name, ExportPreset preset) {
        if (name == null || name.isBlank() || isReservedName(name)) {
            return null;
        }
        String trimmed = name.trim();
        this.map().put(trimmed, preset);
        return trimmed;
    }

    public @Nullable ExportPreset get(String name) {
        return name == null ? null : this.map().get(name);
    }

    public boolean delete(String name) {
        return name != null && this.map().remove(name) != null;
    }

    public boolean contains(String name) {
        return name != null && this.map().containsKey(name.trim());
    }

    public String[] names() {
        return this.map().keySet().toArray(new String[0]);
    }

    public boolean isEmpty() {
        return this.map().isEmpty();
    }

    private Map<String, ExportPreset> map() {
        // Gson may deserialize a missing or null map, or one that doesn't keep insertion order
        if (!(this.presets instanceof LinkedHashMap)) {
            this.presets = this.presets == null ? new LinkedHashMap<>() : new LinkedHashMap<>(this.presets);
        }
        return this.presets;
    }

}
