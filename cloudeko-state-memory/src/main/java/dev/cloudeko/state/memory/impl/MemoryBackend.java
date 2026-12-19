package dev.cloudeko.state.memory.impl;

import dev.cloudeko.state.driver.Backend;
import dev.cloudeko.state.driver.Store;
import io.vertx.core.Context;
import io.vertx.core.Future;
import io.vertx.core.Handler;
import io.vertx.core.Vertx;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

final class MemoryBackend implements Backend {

  private static final long EXPIRY_PERIOD_MILLIS = 60_000;

  private final Context context;
  private final Map<String, MemoryStore> stores = new ConcurrentHashMap<>();

  MemoryBackend(Vertx vertx) {
    this.context = vertx.getOrCreateContext();
    Handler<Long> expiry = _ -> stores.values().forEach(MemoryStore::removeEntriesPastExpiry);
    context.runOnContext(_ -> vertx.setPeriodic(EXPIRY_PERIOD_MILLIS, expiry));
  }

  @Override
  public Store getStore(String name) {
    return stores.computeIfAbsent(name, _ -> new MemoryStore(context));
  }

  @Override
  public Future<Void> close() {
    return Future.succeededFuture();
  }
}
