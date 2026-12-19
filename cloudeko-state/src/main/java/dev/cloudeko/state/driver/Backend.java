package dev.cloudeko.state.driver;

import io.vertx.core.Future;

/**
 * An open backend: one Redis client, one SQL pool, or the service's memory. The service shares it between the
 * connections with an equal specification, and closes it when the last one ends.
 */
public interface Backend {

  /**
   * Returns a store. Getting a store creates nothing.
   *
   * @param name the store's name, checked by the service
   * @return the store
   */
  Store getStore(String name);

  /**
   * Closes the backend and forgets its credentials. The stores' entries stay, except in a backend that keeps them only
   * while it is open.
   *
   * @return done once the backend is closed
   */
  Future<Void> close();
}
