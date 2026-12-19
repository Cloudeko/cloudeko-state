package dev.cloudeko.state.connection.impl;

import dev.cloudeko.state.connection.internal.Entries;
import dev.cloudeko.state.connection.internal.Page;
import dev.cloudeko.state.driver.Condition;
import dev.cloudeko.state.driver.KeyRange;
import dev.cloudeko.state.driver.Store;
import dev.cloudeko.state.driver.StoreEntry;
import io.vertx.core.Future;
import io.vertx.core.buffer.Buffer;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Optional;

final class EntriesImpl implements Entries {

  private static final int ETAG_BYTES = 16;
  private static final SecureRandom RANDOM = new SecureRandom();

  private final Store store;

  EntriesImpl(Store store) {
    this.store = store;
  }

  @Override
  public Future<Optional<StoreEntry>> get(String key) {
    return store.get(key);
  }

  @Override
  public Future<StoreEntry> set(String key, Buffer json, Duration ttl, Condition condition) {
    byte[] etagBytes = new byte[ETAG_BYTES];
    RANDOM.nextBytes(etagBytes);
    String etag = Base64.getUrlEncoder().withoutPadding().encodeToString(etagBytes);
    Instant expireTime = ttl == null ? null : Instant.ofEpochMilli(Instant.now().plus(ttl).toEpochMilli());
    return store.set(new StoreEntry(key, json, etag, expireTime), condition);
  }

  @Override
  public Future<Boolean> delete(String key, Condition condition) {
    return store.delete(key, condition);
  }

  @Override
  public Future<Page> list(String prefix, String lastKey, int size) {
    Future<List<StoreEntry>> entries = store.list(new KeyRange(prefix, lastKey), size + 1);
    return entries.map(page -> new Page(page.subList(0, Math.min(size, page.size())), page.size() > size));
  }

  @Override
  public Future<Long> deleteAll(String prefix) {
    return store.deleteAll(new KeyRange(prefix, null));
  }
}
