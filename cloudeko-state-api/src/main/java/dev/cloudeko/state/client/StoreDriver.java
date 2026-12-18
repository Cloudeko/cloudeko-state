package dev.cloudeko.state.client;

import io.vertx.codegen.annotations.VertxGen;

/**
 * The driver of a store, which says where the service keeps its entries.
 */
@VertxGen
public enum StoreDriver {

  /**
   * The memory of the service. The entries last until the service stops.
   */
  MEMORY,

  /**
   * Redis, at the URL of the {@link ConnectOptions}. The entries are as durable as that Redis.
   */
  REDIS,

  /**
   * A SQL database, at the URL of the {@link ConnectOptions}. The entries last until they are deleted.
   */
  SQL
}
