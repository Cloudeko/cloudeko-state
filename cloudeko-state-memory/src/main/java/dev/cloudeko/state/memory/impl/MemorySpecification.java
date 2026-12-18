package dev.cloudeko.state.memory.impl;

import dev.cloudeko.state.driver.Backend;
import dev.cloudeko.state.driver.BackendSpecification;
import io.vertx.core.Future;
import io.vertx.core.Vertx;

/**
 * The specification of the one memory backend of a driver, which it creates when it is first opened, and keeps open.
 * It is equal only to itself, so every connection of the driver shares its backend.
 */
public final class MemorySpecification implements BackendSpecification {

  private MemoryBackend backend;

  @Override
  public synchronized Future<Backend> connect(Vertx vertx) {
    if (backend == null) {
      backend = new MemoryBackend(vertx);
    }
    return Future.succeededFuture(backend);
  }

  @Override
  public String toString() {
    return "MemorySpecification";
  }
}
