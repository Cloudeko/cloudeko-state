package dev.cloudeko.state.driver;

import io.vertx.core.Future;

/**
 * An open backend: one Redis client, one SQL pool, or the memory of the service. The service shares it between every
 * connection to the same specification, and closes it when the last one ends.
 */
public interface Backend {

  /**
   * Returns a store of the backend. Getting a store creates nothing: a store holds what was written to it.
   *
   * @param name the name of the store, checked by the service
   * @return the store
   */
  Store store(String name);

  /**
   * Closes the backend and forgets its credentials. The entries of its stores stay in the backend, except in a backend
   * that keeps them only as long as it is open.
   *
   * @return done once the backend is closed
   */
  Future<Void> close();
}
