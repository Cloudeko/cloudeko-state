package dev.cloudeko.state.driver;

import io.vertx.core.Future;
import io.vertx.core.buffer.Buffer;
import java.time.Duration;
import java.util.Optional;

/**
 * One store of a backend, which holds entries by key. The service checks every key, prefix, value, etag, size and
 * duration before it calls a store. A value is JSON text. An entry past its expiry is never returned, and every
 * condition treats it as absent. Calls run at the same time, and each write is atomic: of two writes with the same
 * etag, exactly one succeeds.
 */
public interface Store {

  /**
   * Returns the entry of a key.
   *
   * @param key the key
   * @return the entry, or empty when the key has no entry
   */
  Future<Optional<StoreEntry>> get(String key);

  /**
   * Writes the value of a key with a new etag, whatever entry the key has.
   *
   * @param key the key
   * @param json the value as JSON text
   * @param ttl how long the entry lives, or {@code null} when it does not expire
   * @return the entry as written
   */
  Future<StoreEntry> set(String key, Buffer json, Duration ttl);

  /**
   * Writes the value of a key with a new etag, only when the key has no entry. The future fails with a
   * {@link ConditionException} when the key has one.
   *
   * @param key the key
   * @param json the value as JSON text
   * @param ttl how long the entry lives, or {@code null} when it does not expire
   * @return the entry as written
   */
  Future<StoreEntry> setIfAbsent(String key, Buffer json, Duration ttl);

  /**
   * Writes the value of a key with a new etag, only when the entry of the key has an etag. The future fails with a
   * {@link ConditionException} when the key has no entry, or an entry with another etag.
   *
   * @param key the key
   * @param etag the etag the entry must have
   * @param json the value as JSON text
   * @param ttl how long the entry lives, or {@code null} when it does not expire
   * @return the entry as written
   */
  Future<StoreEntry> replace(String key, String etag, Buffer json, Duration ttl);

  /**
   * Deletes the entry of a key.
   *
   * @param key the key
   * @return {@code true} when the key had an entry
   */
  Future<Boolean> delete(String key);

  /**
   * Deletes the entry of a key, only when it has an etag. The future fails with a {@link ConditionException} when the
   * key has no entry, or an entry with another etag.
   *
   * @param key the key
   * @param etag the etag the entry must have
   * @return done once the entry is deleted
   */
  Future<Void> delete(String key, String etag);

  /**
   * Returns a page of the entries under a prefix, in the order of their keys.
   *
   * @param prefix the prefix, or empty for every entry of the store
   * @param size the most entries of the page, 1 to 1000
   * @param lastKey the key after which the page starts, or {@code null} for the first page
   * @return the page
   */
  Future<Page> list(String prefix, int size, String lastKey);

  /**
   * Deletes every entry under a prefix.
   *
   * @param prefix the prefix, or empty for every entry of the store
   * @return the number of entries that were deleted, without the entries past their expiry
   */
  Future<Long> deleteAll(String prefix);
}
