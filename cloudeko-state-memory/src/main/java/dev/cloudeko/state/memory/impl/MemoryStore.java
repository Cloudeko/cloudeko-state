package dev.cloudeko.state.memory.impl;

import dev.cloudeko.state.driver.ConditionException;
import dev.cloudeko.state.driver.Page;
import dev.cloudeko.state.driver.Store;
import dev.cloudeko.state.driver.StoreEntry;
import io.vertx.core.Context;
import io.vertx.core.Future;
import io.vertx.core.Promise;
import io.vertx.core.buffer.Buffer;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.NavigableMap;
import java.util.Optional;
import java.util.TreeMap;
import java.util.concurrent.Callable;

/**
 * A {@link Store} as a sorted map of entries. Every call runs on the context of the backend, one at a time, so a
 * condition and its write are atomic. An etag is 16 random bytes in base64url.
 */
final class MemoryStore implements Store {

  private static final int ETAG_LENGTH = 16;

  private final Context context;
  private final NavigableMap<String, StoreEntry> entries = new TreeMap<>();
  private final SecureRandom random = new SecureRandom();

  MemoryStore(Context context) {
    this.context = context;
  }

  @Override
  public Future<Optional<StoreEntry>> get(String key) {
    return onContext(() -> Optional.ofNullable(liveEntry(key, Instant.now())));
  }

  @Override
  public Future<StoreEntry> set(String key, Buffer json, Duration ttl) {
    return onContext(() -> put(key, json, ttl, Instant.now()));
  }

  @Override
  public Future<StoreEntry> setIfAbsent(String key, Buffer json, Duration ttl) {
    return onContext(() -> putIfAbsent(key, json, ttl));
  }

  @Override
  public Future<StoreEntry> replace(String key, String etag, Buffer json, Duration ttl) {
    return onContext(() -> put(key, etag, json, ttl));
  }

  @Override
  public Future<Boolean> delete(String key) {
    return onContext(() -> remove(key));
  }

  @Override
  public Future<Void> delete(String key, String etag) {
    return onContext(() -> remove(key, etag));
  }

  @Override
  public Future<Page> list(String prefix, int size, String lastKey) {
    return onContext(() -> page(prefix, size, lastKey));
  }

  @Override
  public Future<Long> deleteAll(String prefix) {
    return onContext(() -> removeAll(prefix));
  }

  /**
   * Removes the entries past their expiry. It runs on the context of the backend.
   *
   * @param now the time
   */
  void removeEntriesPastExpiry(Instant now) {
    entries.values().removeIf(entry -> !entry.isLive(now));
  }

  private StoreEntry putIfAbsent(String key, Buffer json, Duration ttl) {
    Instant now = Instant.now();
    if (liveEntry(key, now) != null) {
      throw new ConditionException(key);
    }
    return put(key, json, ttl, now);
  }

  private StoreEntry put(String key, String etag, Buffer json, Duration ttl) {
    Instant now = Instant.now();
    requireEtag(key, etag, now);
    return put(key, json, ttl, now);
  }

  private boolean remove(String key) {
    StoreEntry entry = liveEntry(key, Instant.now());
    entries.remove(key);
    return entry != null;
  }

  private Void remove(String key, String etag) {
    requireEtag(key, etag, Instant.now());
    entries.remove(key);
    return null;
  }

  private Page page(String prefix, int size, String lastKey) {
    Instant now = Instant.now();
    List<StoreEntry> page = new ArrayList<>();
    for (StoreEntry entry : entriesUnder(prefix, lastKey).values()) {
      if (!entry.isLive(now)) {
        continue;
      }
      if (page.size() == size) {
        return new Page(page, true);
      }
      page.add(entry);
    }
    return new Page(page, false);
  }

  private long removeAll(String prefix) {
    Instant now = Instant.now();
    NavigableMap<String, StoreEntry> entriesOfPrefix = entriesUnder(prefix, null);
    long count = entriesOfPrefix.values().stream().filter(entry -> entry.isLive(now)).count();
    entriesOfPrefix.clear();
    return count;
  }

  private StoreEntry put(String key, Buffer json, Duration ttl, Instant now) {
    byte[] etagBytes = new byte[ETAG_LENGTH];
    random.nextBytes(etagBytes);
    String etag = Base64.getUrlEncoder().withoutPadding().encodeToString(etagBytes);
    StoreEntry entry = new StoreEntry(key, json.copy(), etag, ttl == null ? null : now.plus(ttl));
    entries.put(key, entry);
    return entry;
  }

  private StoreEntry liveEntry(String key, Instant now) {
    StoreEntry entry = entries.get(key);
    if (entry != null && !entry.isLive(now)) {
      entries.remove(key);
      return null;
    }
    return entry;
  }

  private void requireEtag(String key, String etag, Instant now) {
    StoreEntry entry = liveEntry(key, now);
    if (entry == null || !entry.etag().equals(etag)) {
      throw new ConditionException(key);
    }
  }

  private NavigableMap<String, StoreEntry> entriesUnder(String prefix, String lastKey) {
    NavigableMap<String, StoreEntry> entriesOfPrefix = prefix.isEmpty() ? entries : entriesOf(prefix);
    return lastKey == null ? entriesOfPrefix : entriesOfPrefix.tailMap(lastKey, false);
  }

  /**
   * Returns the entries whose keys start with the prefix, which ends with {@code /}: the keys from the prefix up to
   * the prefix with {@code 0}, the character after {@code /}, in its place.
   */
  private NavigableMap<String, StoreEntry> entriesOf(String prefix) {
    String end = prefix.substring(0, prefix.length() - 1) + "0";
    return entries.subMap(prefix, true, end, false);
  }

  /**
   * Runs an action on the context of the backend, which alone reads and writes the entries.
   */
  private <Result> Future<Result> onContext(Callable<Result> action) {
    Promise<Result> promise = Promise.promise();
    context.runOnContext(_ -> complete(promise, action));
    return promise.future();
  }

  private <Result> void complete(Promise<Result> promise, Callable<Result> action) {
    try {
      promise.complete(action.call());
    } catch (Exception failure) {
      promise.fail(failure);
    }
  }
}
