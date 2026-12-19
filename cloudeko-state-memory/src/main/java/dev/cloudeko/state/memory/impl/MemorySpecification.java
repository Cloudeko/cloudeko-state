package dev.cloudeko.state.memory.impl;

import dev.cloudeko.state.driver.Backend;
import dev.cloudeko.state.driver.BackendSpecification;
import io.vertx.core.Future;
import io.vertx.core.Vertx;

/**
 * Names a memory driver's one backend. It equals only itself, so all the driver's connections share that backend.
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
