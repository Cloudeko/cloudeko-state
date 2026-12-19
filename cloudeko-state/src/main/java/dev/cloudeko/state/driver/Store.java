package dev.cloudeko.state.driver;

import io.vertx.core.Future;
import java.util.List;
import java.util.Optional;

/**
 * One store of a backend, holding entries by key. Before it calls a store, the service checks every key, prefix, value,
 * etag, size and duration, and makes each entry's etag and expiry. An expired entry is never returned, and every
 * condition counts it as none. Calls run at the same time, and each write or delete is atomic with its condition: of
 * two writes with one etag, exactly one succeeds.
 */
public interface Store {

  /**
   * Returns a key's live entry.
   *
   * @param key the key
   * @return the entry, or empty when the key has none
   */
  Future<Optional<StoreEntry>> get(String key);

  /**
   * Writes an entry when the condition holds, and fails with a {@link ConditionException} when it does not.
   *
   * @param entry the entry, with its new etag and its expiry
   * @param condition the condition on the key's live entry
   * @return the entry as written
   */
  Future<StoreEntry> set(StoreEntry entry, Condition condition);

  /**
   * Deletes a key's entry when the condition holds, and fails with a {@link ConditionException} when it does not.
   *
   * @param key the key
   * @param condition the condition on the key's live entry
   * @return {@code true} when the key had a live entry
   */
  Future<Boolean> delete(String key, Condition condition);

  /**
   * Returns a range's first live entries, in {@link KeyRange#KEY_ORDER}.
   *
   * @param range the keys to list
   * @param limit the most entries to return
   * @return at most {@code limit} entries
   */
  Future<List<StoreEntry>> list(KeyRange range, int limit);

  /**
   * Deletes every entry of a range.
   *
   * @param range the keys to delete, with no key to start after
   * @return how many live entries were deleted
   */
  Future<Long> deleteAll(KeyRange range);
}
