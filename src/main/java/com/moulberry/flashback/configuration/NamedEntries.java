package com.moulberry.flashback.configuration;

import org.jetbrains.annotations.Nullable;

import java.util.Map;

/**
 * Entries saved under a name, kept in the order they were first saved.
 *
 * <p>Subclasses hold the map in their own field, so that each keeps its own key in the config file.
 */
public abstract class NamedEntries<T> {

    /**
     * The entries, never null. Gson's own maps keep insertion order, like a {@link java.util.LinkedHashMap}.
     */
    protected abstract Map<String, T> map();

    /**
     * Whether the name is kept for a built-in entry and can't be saved over.
     */
    protected boolean isReserved(String name) {
        return false;
    }

    /**
     * Saves the entry under the name, replacing any entry that already has it.
     *
     * @return the trimmed name it was saved as, or null if the name is blank or reserved
     */
    public @Nullable String save(String name, T entry) {
        if (name == null || name.isBlank() || this.isReserved(name)) {
            return null;
        }
        String trimmed = name.trim();
        this.map().put(trimmed, entry);
        return trimmed;
    }

    public @Nullable T get(String name) {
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

}
