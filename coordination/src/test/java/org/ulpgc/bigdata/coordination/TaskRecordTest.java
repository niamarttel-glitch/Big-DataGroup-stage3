package org.ulpgc.bigdata.coordination;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TaskRecordTest {

    @Test
    void claimedTaskIsNotClaimableUntilLeaseExpires() {
        TaskRecord task = TaskRecord.create("ingest", 1342, 1000);
        assertTrue(task.claimable(1000));

        task.claim("worker-a", 1000, 500);
        assertFalse(task.claimable(1200));
        assertTrue(task.ownedBy("worker-a"));
        assertTrue(task.claimable(1501));
    }

    @Test
    void takeoverIncrementsAttemptsAndChangesOwner() {
        TaskRecord task = TaskRecord.create("index", 5, 0);
        task.claim("worker-a", 0, 100);
        task.claim("worker-b", 200, 100);
        assertEquals(2, task.attempts);
        assertFalse(task.ownedBy("worker-a"));
        assertTrue(task.ownedBy("worker-b"));
    }

    @Test
    void failRetriesUntilAttemptsAreExhausted() {
        TaskRecord task = TaskRecord.create("ingest", 7, 0);
        task.claim("w", 0, 100);
        task.fail("boom", 10, 2);
        assertEquals(TaskRecord.State.PENDING, task.state);

        task.claim("w", 20, 100);
        task.fail("boom", 30, 2);
        assertEquals(TaskRecord.State.FAILED, task.state);
    }

    @Test
    void jsonRoundTripKeepsState() {
        TaskRecord task = TaskRecord.create("ingest", 9, 42);
        task.claim("w", 42, 100);
        TaskRecord copy = TaskRecord.fromJson(task.toJson());
        assertEquals("ingest:9", copy.key);
        assertEquals(TaskRecord.State.CLAIMED, copy.state);
        assertEquals("w", copy.owner);
    }

    @Test
    void checksumIsStable() {
        assertEquals(DocumentStore.sha256("abc"), DocumentStore.sha256("abc"));
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
                DocumentStore.sha256("abc"));
    }
}
