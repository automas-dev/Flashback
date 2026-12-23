package com.moulberry.flashback.configuration;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Named export presets, kept in the order they were first saved.
 */
public class ExportPresets extends NamedEntries<ExportPreset> {

    /**
     * Name of the built-in preset that restores the default settings. It isn't stored here and
     * can't be saved over.
     */
    public static final String DEFAULT_NAME = "Default";

    private Map<String, ExportPreset> presets = new LinkedHashMap<>();

    public static boolean isReservedName(String name) {
        return name != null && name.trim().equalsIgnoreCase(DEFAULT_NAME);
    }

    @Override
    protected boolean isReserved(String name) {
        return isReservedName(name);
    }

    @Override
    protected Map<String, ExportPreset> map() {
        // A hand-edited config can have "presets": null
        if (this.presets == null) {
            this.presets = new LinkedHashMap<>();
        }
        return this.presets;
    }

}
