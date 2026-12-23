package com.moulberry.flashback.io;

import com.moulberry.flashback.Flashback;
import com.moulberry.flashback.action.Action;
import com.moulberry.flashback.action.ActionRegistry;
import com.moulberry.flashback.playback.ReplayServer;
import io.netty.buffer.Unpooled;
import net.minecraft.SharedConstants;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Uses fake actions which ignore the ReplayServer, so null can be passed in its place.
 */
class ReplayReaderWriterTest {

    private static final List<String> handled = new ArrayList<>();

    /** Reads one int */
    private static class IntAction implements Action {
        private static final IntAction INSTANCE = new IntAction();

        @Override
        public Identifier name() {
            return Identifier.fromNamespaceAndPath("flashback_test", "int");
        }

        @Override
        public void handle(ReplayServer replayServer, RegistryFriendlyByteBuf friendlyByteBuf) {
            handled.add("int:" + friendlyByteBuf.readInt());
        }
    }

    /** Reads nothing */
    private static class EmptyAction implements Action {
        private static final EmptyAction INSTANCE = new EmptyAction();

        @Override
        public Identifier name() {
            return Identifier.fromNamespaceAndPath("flashback_test", "empty");
        }

        @Override
        public void handle(ReplayServer replayServer, RegistryFriendlyByteBuf friendlyByteBuf) {
            handled.add("empty");
        }
    }

    @BeforeAll
    static void setup() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();

        ActionRegistry.register(IntAction.INSTANCE);
        ActionRegistry.register(EmptyAction.INSTANCE);
    }

    @BeforeEach
    void clearHandled() {
        handled.clear();
    }

    private static ReplayWriter newWriter() {
        return new ReplayWriter(RegistryAccess.EMPTY);
    }

    private static ReplayReader newReader(byte[] bytes) {
        return new ReplayReader(Unpooled.wrappedBuffer(bytes), RegistryAccess.EMPTY);
    }

    private static void writeInt(ReplayWriter writer, int value) {
        writer.startAction(IntAction.INSTANCE);
        writer.friendlyByteBuf().writeInt(value);
        writer.finishAction(IntAction.INSTANCE);
    }

    private static byte[] header(int magic, int snapshotSize, String... actions) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        buf.writeInt(magic);
        buf.writeVarInt(actions.length);
        for (String action : actions) {
            buf.writeIdentifier(Identifier.parse(action));
        }
        buf.writeInt(snapshotSize);
        byte[] bytes = new byte[buf.readableBytes()];
        buf.readBytes(bytes);
        return bytes;
    }

    @Test
    void readsBackWrittenActionsInOrder() {
        ReplayWriter writer = newWriter();
        writer.startSnapshot();
        writer.endSnapshot();
        writeInt(writer, 1);
        writer.startAndFinishAction(EmptyAction.INSTANCE);
        writeInt(writer, 2);

        ReplayReader reader = newReader(writer.popBytes());
        assertTrue(reader.handleNextAction(null));
        assertTrue(reader.handleNextAction(null));
        assertTrue(reader.handleNextAction(null));
        assertFalse(reader.handleNextAction(null));
        assertEquals(List.of("int:1", "empty", "int:2"), handled);
    }

    @Test
    void handleNextActionSkipsSnapshot() {
        ReplayWriter writer = newWriter();
        writer.startSnapshot();
        writeInt(writer, 100);
        writer.endSnapshot();
        writeInt(writer, 1);

        ReplayReader reader = newReader(writer.popBytes());
        assertTrue(reader.handleNextAction(null));
        assertFalse(reader.handleNextAction(null));
        assertEquals(List.of("int:1"), handled);
    }

    @Test
    void resetToStartReplaysActions() {
        ReplayWriter writer = newWriter();
        writer.startSnapshot();
        writer.endSnapshot();
        writeInt(writer, 1);

        ReplayReader reader = newReader(writer.popBytes());
        assertTrue(reader.isAtStart());
        reader.handleNextAction(null);
        assertFalse(reader.isAtStart());
        reader.resetToStart();
        assertTrue(reader.isAtStart());
        reader.handleNextAction(null);
        assertEquals(List.of("int:1", "int:1"), handled);
    }

    @Test
    void popBytesResetsWriter() {
        ReplayWriter writer = newWriter();
        writer.startSnapshot();
        writer.endSnapshot();
        writeInt(writer, 1);
        byte[] first = writer.popBytes();

        assertThrows(IllegalStateException.class, () -> writer.startAction(IntAction.INSTANCE));

        writer.startSnapshot();
        writer.endSnapshot();
        writeInt(writer, 1);
        assertArrayEquals(first, writer.popBytes());
    }

    @Test
    void writerRejectsInvalidSnapshotCalls() {
        ReplayWriter writer = newWriter();
        assertThrows(IllegalStateException.class, writer::endSnapshot);
        writer.startSnapshot();
        assertThrows(IllegalStateException.class, writer::startSnapshot);
        writer.endSnapshot();
        assertThrows(IllegalStateException.class, writer::startSnapshot);
        assertThrows(IllegalStateException.class, writer::endSnapshot);
    }

    @Test
    void writerRejectsInvalidActionCalls() {
        ReplayWriter writer = newWriter();
        assertThrows(IllegalStateException.class, () -> writer.startAction(IntAction.INSTANCE));
        assertThrows(IllegalStateException.class, () -> writer.startAndFinishAction(IntAction.INSTANCE));

        writer.startSnapshot();
        assertThrows(IllegalStateException.class, () -> writer.finishAction(IntAction.INSTANCE));

        writer.startAction(IntAction.INSTANCE);
        assertThrows(RuntimeException.class, () -> writer.startAction(EmptyAction.INSTANCE));
        assertThrows(RuntimeException.class, () -> writer.startAndFinishAction(EmptyAction.INSTANCE));
        assertThrows(IllegalStateException.class, () -> writer.finishAction(EmptyAction.INSTANCE));
        assertThrows(IllegalStateException.class, writer::popBytes);
    }

    @Test
    void readerRejectsInvalidHeaders() {
        assertThrows(RuntimeException.class, () -> newReader(header(0x12345678, 0)));
        assertThrows(RuntimeException.class, () -> newReader(header(Flashback.MAGIC, -1)));
        assertThrows(RuntimeException.class, () -> newReader(header(Flashback.MAGIC, 0, "flashback_test:missing")));
    }

    @Test
    void readerSkipsUnknownOptionalActions() {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        buf.writeBytes(header(Flashback.MAGIC, 0, "flashback_test:missing_optional", "flashback_test:int"));
        buf.writeVarInt(0);
        buf.writeInt(3);
        buf.writeBytes(new byte[]{1, 2, 3});
        buf.writeVarInt(1);
        buf.writeInt(4);
        buf.writeInt(42);

        ReplayReader reader = new ReplayReader(buf, RegistryAccess.EMPTY);
        assertTrue(reader.handleNextAction(null));
        assertEquals(List.of(), handled);
        assertTrue(reader.handleNextAction(null));
        assertEquals(List.of("int:42"), handled);
        assertFalse(reader.handleNextAction(null));
    }

    @Test
    void readerRejectsUnknownActionId() {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        buf.writeBytes(header(Flashback.MAGIC, 0, "flashback_test:int"));
        buf.writeVarInt(5);
        buf.writeInt(0);

        ReplayReader reader = new ReplayReader(buf, RegistryAccess.EMPTY);
        assertThrows(RuntimeException.class, () -> reader.handleNextAction(null));
    }

    @Test
    void readerRejectsActionsThatLeaveUnreadBytes() {
        ReplayWriter writer = newWriter();
        writer.startSnapshot();
        writer.endSnapshot();
        writer.startAction(EmptyAction.INSTANCE);
        writer.friendlyByteBuf().writeInt(1);
        writer.finishAction(EmptyAction.INSTANCE);

        ReplayReader reader = newReader(writer.popBytes());
        assertThrows(RuntimeException.class, () -> reader.handleNextAction(null));
    }

}
