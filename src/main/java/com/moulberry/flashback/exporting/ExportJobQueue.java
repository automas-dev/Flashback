package com.moulberry.flashback.exporting;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Export jobs waiting to be run. Jobs stay in the queue after they run, so the same set of shots
 * can be exported again later. They only leave the queue when removed.
 * <p>
 * Each replay has its own queue, kept until the game closes: jobs hold their replay's editor state,
 * so they can't run in another replay.
 */
public class ExportJobQueue {

    private static final Map<UUID, List<ExportSettings>> queuesByReplay = new HashMap<>();

    /**
     * The open replay's queue.
     */
    public static List<ExportSettings> queuedJobs = new ArrayList<>();
    private static boolean drainingQueue = false;

    // Index of the next job to start while running the whole queue
    private static int nextJobIndex = 0;

    private static @Nullable UUID replayIdentifier = null;

    /**
     * Called with the open replay. Switches to that replay's queue, stopping any run of another
     * replay's queue.
     */
    public static void useReplay(UUID replay) {
        if (!replay.equals(replayIdentifier)) {
            // Don't keep an entry for every replay opened, only for those with queued jobs
            if (replayIdentifier != null && queuedJobs.isEmpty()) {
                queuesByReplay.remove(replayIdentifier);
            }
            drainingQueue = false;
            nextJobIndex = 0;
            replayIdentifier = replay;
            queuedJobs = queuesByReplay.computeIfAbsent(replay, id -> new ArrayList<>());
        }
    }

    /**
     * @return whether the whole queue is being run
     */
    public static boolean isRunning() {
        return drainingQueue;
    }

    public static int count() {
        return queuedJobs.size();
    }

    /**
     * Starts running every job in the queue, from the first.
     */
    public static void startAll() {
        if (queuedJobs.isEmpty()) {
            return;
        }
        nextJobIndex = 0;
        drainingQueue = true;
    }

    public static void stop() {
        drainingQueue = false;
    }

    /**
     * While running the whole queue, returns the next job to run and moves past it, or stops and
     * returns null when every job has been run. The job stays in the queue.
     */
    public static @Nullable ExportSettings takeNextJob() {
        if (!drainingQueue) {
            return null;
        }
        if (nextJobIndex >= queuedJobs.size()) {
            drainingQueue = false;
            return null;
        }
        return jobToRun(nextJobIndex++);
    }

    /**
     * Returns the settings to run the job at the index with. Jobs stay queued to be run again, so
     * each run gets its own copy of the editor state, which exporting changes.
     */
    public static ExportSettings jobToRun(int index) {
        return queuedJobs.get(index).withEditorStateCopy();
    }

    public static void remove(int index) {
        if (index < 0 || index >= queuedJobs.size()) {
            return;
        }
        queuedJobs.remove(index);
        // Keep pointing at the same next job
        if (index < nextJobIndex) {
            nextJobIndex -= 1;
        }
    }

    public static void clear() {
        queuedJobs.clear();
        drainingQueue = false;
        nextJobIndex = 0;
    }

}
