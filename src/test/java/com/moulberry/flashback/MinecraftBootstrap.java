package com.moulberry.flashback;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

/**
 * Bootstraps Minecraft before a test class runs, including before its @BeforeAll methods.
 * Needed by tests that touch game content: {@code @ExtendWith(MinecraftBootstrap.class)}
 */
public class MinecraftBootstrap implements BeforeAllCallback {

    @Override
    public void beforeAll(ExtensionContext context) {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

}
