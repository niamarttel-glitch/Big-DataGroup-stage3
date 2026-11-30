package org.ulpgc.bigdata.coordination;

import com.hazelcast.core.HazelcastInstance;
import com.hazelcast.map.IMap;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * Shared task board stored in a distributed map (with backups on another member).
 *
 * - submit() is idempotent: the same task key is stored once (no duplicate downloads).
 * - claimNext() is atomic per task (per-key lock) and gives the worker a lease.
 * - If a worker dies, its lease expires and another worker takes the task over.
 * - complete()/fail()/heartbeat() are accepted only from the current owner, so a
 *   worker that lost its lease cannot overwrite the result of the one that took over.
 * - Time comes from the cluster clock, so lease checks do not depend on each PC's clock.
 */
public final class TaskBoard {

    public static final String MAP_NAME = "tasks";

    private final HazelcastInstance hazelcast;
    private final IMap<String, String> map;
    private final long leaseMs;
    private final int maxAttempts;

    public TaskBoard(HazelcastInstance hazelcast, long leaseMs, int maxAttempts) {
        this.hazelcast = hazelcast;
        this.map = hazelcast.getMap(MAP_NAME);
        this.leaseMs = leaseMs;
        this.maxAttempts = maxAttempts;
    }

    private long now() {
        return hazelcast.getCluster().getClusterTime();
    }

    /** @return true if the task was new, false if it already existed. */
    public boolean submit(String type, int bookId) {
        TaskRecord record = TaskRecord.create(type, bookId, now());
        return map.putIfAbsent(record.key, record.toJson()) == null;
    }

    public Optional<TaskRecord> get(String type, int bookId) {
        String json = map.get(TaskRecord.keyOf(type, bookId));
        return json == null ? Optional.empty() : Optional.of(TaskRecord.fromJson(json));
    }

    public List<TaskRecord> all() {
        List<TaskRecord> records = new ArrayList<>();
        for (String json : map.values()) {
            records.add(TaskRecord.fromJson(json));
        }
        records.sort((a, b) -> a.key.compareTo(b.key));
        return records;
    }

    public Optional<TaskRecord> claimNext(String type, String workerId) {
        String prefix = type + ":";
        for (String key : new ArrayList<>(map.keySet())) {
            if (!key.startsWith(prefix)) continue;
            Optional<TaskRecord> claimed = tryClaim(key, workerId);
            if (claimed.isPresent()) return claimed;
        }
        return Optional.empty();
    }

    public boolean heartbeat(String type, int bookId, String workerId) {
        return update(TaskRecord.keyOf(type, bookId), workerId,
                record -> record.heartbeat(now(), leaseMs));
    }

    public boolean complete(String type, int bookId, String workerId, String result) {
        return update(TaskRecord.keyOf(type, bookId), workerId,
                record -> record.complete(result, now()));
    }

    public boolean fail(String type, int bookId, String workerId, String message) {
        return update(TaskRecord.keyOf(type, bookId), workerId,
                record -> record.fail(message, now(), maxAttempts));
    }

    private Optional<TaskRecord> tryClaim(String key, String workerId) {
        return withLock(key, Optional.<TaskRecord>empty(), () -> {
            String json = map.get(key);
            if (json == null) return Optional.<TaskRecord>empty();
            TaskRecord record = TaskRecord.fromJson(json);
            long now = now();
            if (!record.claimable(now)) return Optional.<TaskRecord>empty();
            if (record.attempts >= maxAttempts) {
                record.markFailed("Gave up after " + record.attempts + " attempts", now);
                map.set(key, record.toJson());
                return Optional.<TaskRecord>empty();
            }
            record.claim(workerId, now, leaseMs);
            map.set(key, record.toJson());
            return Optional.of(record);
        });
    }

    private boolean update(String key, String workerId, java.util.function.Consumer<TaskRecord> change) {
        return withLock(key, Boolean.FALSE, () -> {
            String json = map.get(key);
            if (json == null) return Boolean.FALSE;
            TaskRecord record = TaskRecord.fromJson(json);
            if (!record.ownedBy(workerId)) return Boolean.FALSE;
            change.accept(record);
            map.set(key, record.toJson());
            return Boolean.TRUE;
        });
    }

    /** Runs the action holding the per-key lock; the lock lease frees it if this process dies. */
    private <T> T withLock(String key, T onBusy, Supplier<T> action) {
        boolean locked = false;
        try {
            locked = map.tryLock(key, 2, TimeUnit.SECONDS, 10, TimeUnit.SECONDS);
            if (!locked) return onBusy;
            return action.get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return onBusy;
        } finally {
            if (locked) {
                map.unlock(key);
            }
        }
    }
}
