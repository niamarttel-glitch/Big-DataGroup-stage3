package org.ulpgc.bigdata.coordination;

import com.google.gson.Gson;
import com.hazelcast.core.HazelcastInstance;
import com.hazelcast.map.IMap;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * Documents (book texts) in a distributed map with backups, so any worker can read a
 * document another worker stored, without copying files by hand.
 * Every document carries a SHA-256 checksum for the integrity checks.
 */
public final class DocumentStore {

    public static final String MAP_NAME = "documents";
    private static final Gson GSON = new Gson();

    public static final class Doc {
        public int bookId;
        public String text;
        public String sha256;
        public long bytes;
        public String storedBy;
        public long storedAt;
    }

    private final IMap<Integer, String> map;

    public DocumentStore(HazelcastInstance hazelcast) {
        this.map = hazelcast.getMap(MAP_NAME);
    }

    public Doc put(int bookId, String text, String workerId) {
        Doc doc = new Doc();
        doc.bookId = bookId;
        doc.text = text;
        doc.sha256 = sha256(text);
        doc.bytes = text.getBytes(StandardCharsets.UTF_8).length;
        doc.storedBy = workerId;
        doc.storedAt = System.currentTimeMillis();
        map.set(bookId, GSON.toJson(doc));
        return doc;
    }

    public Optional<Doc> get(int bookId) {
        String json = map.get(bookId);
        return json == null ? Optional.empty() : Optional.of(GSON.fromJson(json, Doc.class));
    }

    public boolean contains(int bookId) {
        return map.containsKey(bookId);
    }

    public Set<Integer> ids() {
        return new TreeSet<>(map.keySet());
    }

    public static String sha256(String text) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(text.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : hash) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
