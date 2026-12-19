package dev.cloudeko.state.connection.internal;

import dev.cloudeko.state.driver.Condition;
import dev.cloudeko.state.driver.StoreEntry;
import io.vertx.core.Future;
import io.vertx.core.buffer.Buffer;
import java.time.Duration;
import java.util.Optional;

/**
 * A connection's entries. Each write gets a new etag, 16 random bytes in base64url. An entry with a time to live
 * expires that long after the write, to the millisecond.
 */
public interface Entries {

  Future<Optional<StoreEntry>> get(String key);

  /**
   * Writes a key's value with a new etag when the condition holds, and fails with a
   * {@link dev.cloudeko.state.driver.ConditionException} when it does not.
   *
   * @param key the key
   * @param json the value as JSON text
   * @param ttl how long the entry lives, or {@code null} when it never expires
   * @param condition the condition on the key's live entry
   * @return the entry as written
   */
  Future<StoreEntry> set(String key, Buffer json, Duration ttl, Condition condition);

  /**
   * Deletes a key's entry when the condition holds, and fails with a
   * {@link dev.cloudeko.state.driver.ConditionException} when it does not.
   *
   * @param key the key
   * @param condition the condition on the key's live entry
   * @return {@code true} when the key had a live entry
   */
  Future<Boolean> delete(String key, Condition condition);

  /**
   * Returns a page of the live entries under a prefix.
   *
   * @param prefix the prefix, or empty for every entry
   * @param lastKey the previous page's last key, or {@code null} for the first page
   * @param size the page's most entries, 1 to 1000
   * @return the page
   */
  Future<Page> list(String prefix, String lastKey, int size);

  Future<Long> deleteAll(String prefix);
}
