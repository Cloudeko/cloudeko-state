package dev.cloudeko.state.connection.internal;

import io.vertx.core.Future;
import io.vertx.core.Handler;
import java.time.Duration;

/**
 * A backend and the connections that share it. It opens the backend when it is created, and closes it when the last
 * connection ends. Every method runs on the context it was created on, and so do its handler and its connections' idle
 * timers.
 */
public interface BackendReference {

  /**
   * Connects to a store once the backend is open. It fails with the backend's failure, unchanged, when the backend
   * cannot open.
   *
   * @param storeName the store's name, checked
   * @param idleTimeout how long the connection lives without a call
   * @return the connection
   */
  Future<Connection> connect(String storeName, Duration idleTimeout);

  /**
   * Returns the live connection with a token.
   *
   * @param token the token
   * @return the connection, or {@code null} when no live connection has the token
   */
  Connection findConnection(String token);

  int getConnectionCount();

  /**
   * Sets what runs when no connection can use the backend any more: once it fails to open, or once its last connection
   * ends.
   *
   * @param handler the handler
   * @return this
   */
  BackendReference closeHandler(Handler<Void> handler);

  Future<Void> close();
}
