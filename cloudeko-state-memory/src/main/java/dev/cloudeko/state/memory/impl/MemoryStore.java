package dev.cloudeko.state.memory.impl;

import dev.cloudeko.state.driver.Condition;
import dev.cloudeko.state.driver.ConditionException;
import dev.cloudeko.state.driver.KeyRange;
import dev.cloudeko.state.driver.Store;
import dev.cloudeko.state.driver.StoreEntry;
import io.vertx.core.Context;
import io.vertx.core.Future;
import io.vertx.core.Promise;
import java.time.Instant;
import java.util.List;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Supplier;

/**
 * Runs every call on the backend's context, one at a time, so a condition and its write are atomic.
 */
final class MemoryStore implements Store {

  private final Context context;
  private final NavigableMap<String, StoreEntry> entries = new TreeMap<>(KeyRange.KEY_ORDER);

  MemoryStore(Context context) {
    this.context = context;
  }

  @Override
  public Future<Optional<StoreEntry>> get(String key) {
    return onContext(() -> Optional.ofNullable(findLive(key)));
  }

  @Override
  public Future<StoreEntry> set(StoreEntry entry, Condition condition) {
    return onContext(() -> {
      if (!condition.holds(findLive(entry.key()))) {
        throw new ConditionException(entry.key());
      }
      entries.put(entry.key(), new StoreEntry(entry.key(), entry.json().copy(), entry.etag(), entry.expireTime()));
      return entry;
    });
  }

  @Override
  public Future<Boolean> delete(String key, Condition condition) {
    return onContext(() -> {
      StoreEntry entry = findLive(key);
      if (!condition.holds(entry)) {
        throw new ConditionException(key);
      }
      entries.remove(key);
      return entry != null;
    });
  }

  @Override
  public Future<List<StoreEntry>> list(KeyRange range, int limit) {
    return onContext(() -> {
      Instant now = Instant.now();
      return findIn(range).values().stream().filter(entry -> entry.isLive(now)).limit(limit).toList();
    });
  }

  @Override
  public Future<Long> deleteAll(KeyRange range) {
    return onContext(() -> {
      Instant now = Instant.now();
      NavigableMap<String, StoreEntry> entriesOfRange = findIn(range);
      long count = entriesOfRange.values().stream().filter(entry -> entry.isLive(now)).count();
      entriesOfRange.clear();
      return count;
    });
  }

  void removeEntriesPastExpiry() {
    Instant now = Instant.now();
    entries.values().removeIf(entry -> !entry.isLive(now));
  }

  private StoreEntry findLive(String key) {
    StoreEntry entry = entries.get(key);
    if (entry != null && !entry.isLive(Instant.now())) {
      entries.remove(key);
      return null;
    }
    return entry;
  }

  private NavigableMap<String, StoreEntry> findIn(KeyRange range) {
    String lowerBound = Objects.requireNonNullElse(range.lowerBound(), "");
    String upperBound = range.upperBound();
    return upperBound == null
        ? entries.tailMap(lowerBound, false)
        : entries.subMap(lowerBound, false, upperBound, false);
  }

  private <Value> Future<Value> onContext(Supplier<Value> action) {
    Promise<Value> promise = Promise.promise();
    context.runOnContext(_ -> {
      try {
        promise.complete(action.get());
      } catch (RuntimeException failure) {
        promise.fail(failure);
      }
    });
    return promise.future();
  }
}
