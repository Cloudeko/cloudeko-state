package dev.cloudeko.state.client;

import io.vertx.codegen.annotations.VertxGen;

/**
 * Where a store keeps its entries.
 */
@VertxGen
public enum StoreDriver {

  /**
   * The service's memory. The entries last until the service stops.
   */
  MEMORY,

  /**
   * Redis, at the URL that {@link ConnectOptions} gives. The entries are as durable as that Redis.
   */
  REDIS,

  /**
   * A SQL database, at the URL that {@link ConnectOptions} gives. The entries last until they are deleted.
   */
  SQL
}
