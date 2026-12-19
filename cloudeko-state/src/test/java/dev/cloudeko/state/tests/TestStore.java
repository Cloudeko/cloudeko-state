package dev.cloudeko.state.tests;

import dev.cloudeko.state.driver.Condition;
import dev.cloudeko.state.driver.ConditionException;
import dev.cloudeko.state.driver.KeyRange;
import dev.cloudeko.state.driver.Store;
import dev.cloudeko.state.driver.StoreEntry;
import io.vertx.core.Future;
import java.util.List;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Stream;

final class TestStore implements Store {

  private final NavigableMap<String, StoreEntry> entries = new TreeMap<>(KeyRange.KEY_ORDER);

  @Override
  public synchronized Future<Optional<StoreEntry>> get(String key) {
    return Future.succeededFuture(Optional.ofNullable(entries.get(key)));
  }

  @Override
  public synchronized Future<StoreEntry> set(StoreEntry entry, Condition condition) {
    if (!condition.holds(entries.get(entry.key()))) {
      return Future.failedFuture(new ConditionException(entry.key()));
    }
    entries.put(entry.key(), entry);
    return Future.succeededFuture(entry);
  }

  @Override
  public synchronized Future<Boolean> delete(String key, Condition condition) {
    if (!condition.holds(entries.get(key))) {
      return Future.failedFuture(new ConditionException(key));
    }
    return Future.succeededFuture(entries.remove(key) != null);
  }

  @Override
  public synchronized Future<List<StoreEntry>> list(KeyRange range, int limit) {
    String lowerBound = Objects.requireNonNullElse(range.lowerBound(), "");
    Stream<StoreEntry> after = entries.tailMap(lowerBound, false).values().stream();
    return Future.succeededFuture(after.filter(entry -> entry.key().startsWith(range.prefix())).limit(limit).toList());
  }

  @Override
  public synchronized Future<Long> deleteAll(KeyRange range) {
    long count = entries.keySet().stream().filter(key -> key.startsWith(range.prefix())).count();
    entries.keySet().removeIf(key -> key.startsWith(range.prefix()));
    return Future.succeededFuture(count);
  }
}
