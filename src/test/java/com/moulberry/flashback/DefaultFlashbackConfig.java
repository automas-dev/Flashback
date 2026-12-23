package com.moulberry.flashback;

import com.moulberry.flashback.configuration.FlashbackConfigV1;
import org.junit.jupiter.api.extension.AfterAllCallback;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.ExtensionContext;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;

/**
 * Gives a test class a default config from {@link Flashback#getConfig()}, normally loaded by Flashback's initializer.
 * Needed by tests that create an EditorState: {@code @ExtendWith(DefaultFlashbackConfig.class)}
 */
public class DefaultFlashbackConfig implements BeforeAllCallback, AfterAllCallback {

    private static final ExtensionContext.Namespace NAMESPACE = ExtensionContext.Namespace.create(DefaultFlashbackConfig.class);
    private static final String PREVIOUS = "previous";

    @Override
    public void beforeAll(ExtensionContext context) throws ReflectiveOperationException {
        Field field = configField();
        context.getStore(NAMESPACE).put(PREVIOUS, field.get(null));

        Constructor<FlashbackConfigV1> constructor = FlashbackConfigV1.class.getDeclaredConstructor();
        constructor.setAccessible(true);
        field.set(null, constructor.newInstance());
    }

    @Override
    public void afterAll(ExtensionContext context) throws ReflectiveOperationException {
        configField().set(null, context.getStore(NAMESPACE).get(PREVIOUS));
    }

    private static Field configField() throws NoSuchFieldException {
        Field field = Flashback.class.getDeclaredField("config");
        field.setAccessible(true);
        return field;
    }

}
