package dev.cloudeko.state.memory.impl;

import dev.cloudeko.state.driver.Backend;
import dev.cloudeko.state.driver.Store;
import io.vertx.core.Context;
import io.vertx.core.Future;
import io.vertx.core.Vertx;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The memory of the service: a {@link MemoryStore} per name, whose entries only the context the backend was created
 * on reads and writes. Every minute, each store removes its entries past their expiry, which no store returns in the
 * meantime. Closing the backend keeps the entries, for the next connection.
 */
final class MemoryBackend implements Backend {

  private static final long EXPIRY_INTERVAL = 60_000;

  private final Context context;
  private final Map<String, MemoryStore> stores = new ConcurrentHashMap<>();

  MemoryBackend(Vertx vertx) {
    this.context = vertx.getOrCreateContext();
    context.runOnContext(_ -> vertx.setPeriodic(EXPIRY_INTERVAL, _ -> removeEntriesPastExpiry()));
  }

  @Override
  public Store store(String name) {
    return stores.computeIfAbsent(name, _ -> new MemoryStore(context));
  }

  private void removeEntriesPastExpiry() {
    Instant now = Instant.now();
    stores.values().forEach(store -> store.removeEntriesPastExpiry(now));
  }

  @Override
  public Future<Void> close() {
    return Future.succeededFuture();
  }
}
