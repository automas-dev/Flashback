package com.moulberry.flashback.exporting;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExportJobQueueTest {

    private static ExportSettings job(String name) {
        return new ExportSettings(name, null,
            null, 0, 0,
            1920, 1080, 0, 100,
            null, 1.0f,
            60, false, false,
            null, null, "libx264", 0, false, false, false,
            false, null,
            Path.of(name + ".mp4"), "%04d");
    }

    private static String nextName() {
        ExportSettings next = ExportJobQueue.takeNextJob();
        return next == null ? null : next.name();
    }

    @BeforeEach
    @AfterEach
    void resetQueue() {
        ExportJobQueue.clear();
    }

    @Test
    void runningTheQueueKeepsTheJobs() {
        ExportJobQueue.queuedJobs.add(job("a"));
        ExportJobQueue.queuedJobs.add(job("b"));

        ExportJobQueue.startAll();
        assertEquals("a", nextName());
        assertEquals("b", nextName());
        assertNull(nextName());

        assertFalse(ExportJobQueue.drainingQueue);
        assertEquals(2, ExportJobQueue.count());
    }

    @Test
    void queueCanBeRunAgain() {
        ExportJobQueue.queuedJobs.add(job("a"));
        ExportJobQueue.startAll();
        assertEquals("a", nextName());
        assertNull(nextName());

        ExportJobQueue.startAll();
        assertEquals("a", nextName());
        assertNull(nextName());
    }

    @Test
    void startAllRestartsFromTheFirstJob() {
        ExportJobQueue.queuedJobs.add(job("a"));
        ExportJobQueue.queuedJobs.add(job("b"));
        ExportJobQueue.startAll();
        assertEquals("a", nextName());

        ExportJobQueue.startAll();
        assertEquals("a", nextName());
    }

    @Test
    void startAllOnEmptyQueueDoesNothing() {
        ExportJobQueue.startAll();
        assertFalse(ExportJobQueue.drainingQueue);
        assertNull(nextName());
    }

    @Test
    void nothingIsTakenWhenNotRunning() {
        ExportJobQueue.queuedJobs.add(job("a"));
        assertNull(nextName());
    }

    @Test
    void stopEndsTheRunAndKeepsJobs() {
        ExportJobQueue.queuedJobs.add(job("a"));
        ExportJobQueue.queuedJobs.add(job("b"));
        ExportJobQueue.startAll();
        assertEquals("a", nextName());

        ExportJobQueue.stop();
        assertNull(nextName());
        assertEquals(2, ExportJobQueue.count());
    }

    @Test
    void removingAnEarlierJobDoesNotSkipTheNextOne() {
        ExportJobQueue.queuedJobs.add(job("a"));
        ExportJobQueue.queuedJobs.add(job("b"));
        ExportJobQueue.queuedJobs.add(job("c"));
        ExportJobQueue.startAll();
        assertEquals("a", nextName());

        ExportJobQueue.remove(0);
        assertEquals("b", nextName());

        ExportJobQueue.remove(2);
        ExportJobQueue.remove(-1);
        ExportJobQueue.remove(1);
        assertNull(nextName());
        assertEquals(1, ExportJobQueue.count());
    }

    @Test
    void clearEmptiesAndStops() {
        ExportJobQueue.queuedJobs.add(job("a"));
        ExportJobQueue.startAll();
        ExportJobQueue.clear();
        assertTrue(ExportJobQueue.queuedJobs.isEmpty());
        assertFalse(ExportJobQueue.drainingQueue);
    }

    @Test
    void eachReplayHasItsOwnQueue() {
        UUID replayA = UUID.randomUUID();
        UUID replayB = UUID.randomUUID();
        ExportJobQueue.useReplay(replayA);
        ExportJobQueue.queuedJobs.add(job("a"));
        ExportJobQueue.startAll();

        // Staying in the same replay keeps the queue running
        ExportJobQueue.useReplay(replayA);
        assertEquals(1, ExportJobQueue.count());
        assertTrue(ExportJobQueue.drainingQueue);

        // Another replay shows its own queue and stops the run
        ExportJobQueue.useReplay(replayB);
        assertEquals(0, ExportJobQueue.count());
        assertFalse(ExportJobQueue.drainingQueue);
        ExportJobQueue.queuedJobs.add(job("b"));

        // Going back shows the first replay's jobs again
        ExportJobQueue.useReplay(replayA);
        assertEquals(1, ExportJobQueue.count());
        ExportJobQueue.startAll();
        assertEquals("a", nextName());
        assertNull(nextName());

        ExportJobQueue.useReplay(replayB);
        assertEquals("b", ExportJobQueue.queuedJobs.getFirst().name());
    }

    @Test
    void editorStateCopyKeepsTheOtherSettings() {
        ExportSettings original = job("a");
        ExportSettings copy = original.withEditorStateCopy();
        assertNotSame(original, copy);
        assertEquals(original, copy);
        assertSame(original.output(), copy.output());
    }

}
