package com.moulberry.flashback.configuration;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Named editor workspaces, kept in the order they were first saved.
 */
public class Workspaces extends NamedEntries<Workspace> {

    private Map<String, Workspace> workspaces = new LinkedHashMap<>();

    @Override
    protected Map<String, Workspace> map() {
        // A hand-edited config can have "workspaces": null
        if (this.workspaces == null) {
            this.workspaces = new LinkedHashMap<>();
        }
        return this.workspaces;
    }

}
