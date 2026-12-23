package com.moulberry.flashback.exporting;

import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Export jobs waiting to be run. Jobs stay in the queue after they run, so the same set of shots
 * can be exported again later. They only leave the queue when removed.
 */
public class ExportJobQueue {

    public static List<ExportSettings> queuedJobs = new ArrayList<>();
    public static boolean drainingQueue = false;

    // Index of the next job to start while running the whole queue
    private static int nextJobIndex = 0;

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
        if (nextJobIndex < 0 || nextJobIndex >= queuedJobs.size()) {
            drainingQueue = false;
            return null;
        }
        return queuedJobs.get(nextJobIndex++);
    }

    /**
     * @return the index of the job that is running or about to run, or -1 if the queue isn't running
     */
    public static int runningJobIndex() {
        return drainingQueue ? nextJobIndex - 1 : -1;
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
