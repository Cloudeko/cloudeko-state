package dev.cloudeko.state.tests;

import dev.cloudeko.state.driver.Page;
import dev.cloudeko.state.driver.Store;
import dev.cloudeko.state.driver.StoreEntry;
import io.vertx.core.Future;
import io.vertx.core.buffer.Buffer;
import java.time.Duration;
import java.time.Instant;
import java.util.NavigableMap;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Stream;

final class TestStore implements Store {

  private final NavigableMap<String, StoreEntry> entries = new TreeMap<>();
  private int revision;

  @Override
  public synchronized Future<Optional<StoreEntry>> get(String key) {
    return Future.succeededFuture(Optional.ofNullable(entries.get(key)));
  }

  @Override
  public synchronized Future<StoreEntry> set(String key, Buffer json, Duration ttl) {
    Instant expireTime = ttl == null ? null : Instant.now().plus(ttl);
    StoreEntry entry = new StoreEntry(key, json, Integer.toString(++revision), expireTime);
    entries.put(key, entry);
    return Future.succeededFuture(entry);
  }

  @Override
  public Future<StoreEntry> setIfAbsent(String key, Buffer json, Duration ttl) {
    return set(key, json, ttl);
  }

  @Override
  public Future<StoreEntry> replace(String key, String etag, Buffer json, Duration ttl) {
    return set(key, json, ttl);
  }

  @Override
  public synchronized Future<Boolean> delete(String key) {
    return Future.succeededFuture(entries.remove(key) != null);
  }

  @Override
  public Future<Void> delete(String key, String etag) {
    return delete(key).mapEmpty();
  }

  @Override
  public synchronized Future<Page> list(String prefix, int size, String lastKey) {
    Stream<StoreEntry> matches = entries.values().stream().filter(entry -> entry.key().startsWith(prefix));
    return Future.succeededFuture(new Page(matches.limit(size).toList(), false));
  }

  @Override
  public synchronized Future<Long> deleteAll(String prefix) {
    long count = entries.keySet().stream().filter(key -> key.startsWith(prefix)).count();
    entries.keySet().removeIf(key -> key.startsWith(prefix));
    return Future.succeededFuture(count);
  }
}
