package org.ulpgc.bigdata.coordination;

import com.google.gson.Gson;

/**
 * State of one unit of work (e.g. "ingest:1342"). Pure logic, no Hazelcast here.
 *
 * PENDING -> CLAIMED (owner + lease) -> DONE
 *                     \-> lease expired -> claimable again (attempts + 1)
 *                     \-> fail() -> PENDING, or FAILED when attempts are exhausted
 */
public final class TaskRecord {

    public enum State { PENDING, CLAIMED, DONE, FAILED }

    private static final Gson GSON = new Gson();

    public String key;
    public String type;
    public int bookId;
    public State state;
    public String owner;
    public int attempts;
    public long leaseUntil;
    public long createdAt;
    public long updatedAt;
    public String error;
    public String result;

    public static String keyOf(String type, int bookId) {
        return type + ":" + bookId;
    }

    public static TaskRecord create(String type, int bookId, long now) {
        TaskRecord record = new TaskRecord();
        record.key = keyOf(type, bookId);
        record.type = type;
        record.bookId = bookId;
        record.state = State.PENDING;
        record.createdAt = now;
        record.updatedAt = now;
        return record;
    }

    /** Free to take: never claimed, or claimed but the owner stopped renewing the lease. */
    public boolean claimable(long now) {
        return state == State.PENDING || (state == State.CLAIMED && leaseUntil < now);
    }

    public boolean ownedBy(String worker) {
        return state == State.CLAIMED && worker != null && worker.equals(owner);
    }

    public void claim(String worker, long now, long leaseMs) {
        state = State.CLAIMED;
        owner = worker;
        attempts++;
        leaseUntil = now + leaseMs;
        updatedAt = now;
    }

    public void heartbeat(long now, long leaseMs) {
        leaseUntil = now + leaseMs;
        updatedAt = now;
    }

    public void complete(String resultText, long now) {
        state = State.DONE;
        result = resultText;
        error = null;
        updatedAt = now;
    }

    /** Releases the task for a retry, or gives up when attempts are exhausted. */
    public void fail(String message, long now, int maxAttempts) {
        error = message;
        owner = null;
        state = attempts >= maxAttempts ? State.FAILED : State.PENDING;
        updatedAt = now;
    }

    public void markFailed(String message, long now) {
        error = message;
        owner = null;
        state = State.FAILED;
        updatedAt = now;
    }

    public String toJson() {
        return GSON.toJson(this);
    }

    public static TaskRecord fromJson(String json) {
        return GSON.fromJson(json, TaskRecord.class);
    }
}
