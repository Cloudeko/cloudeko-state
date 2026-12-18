package dev.cloudeko.state.connection.internal;

import dev.cloudeko.state.connection.impl.BackendReferenceImpl;
import dev.cloudeko.state.driver.BackendSpecification;
import io.vertx.core.Context;
import io.vertx.core.Future;
import io.vertx.core.Handler;
import java.time.Duration;

/**
 * A backend that connections share, and the connections that use it. It opens the backend when it is created, and
 * closes it when its last connection ends. Every method runs on the context it was created on, and so do its handler
 * and the idle timers of its connections.
 */
public interface BackendReference {

  /**
   * Creates the reference, and starts to open its backend.
   *
   * @param context the context of the service, which runs every method
   * @param specification the specification of the backend
   * @return the reference, with no connection yet
   */
  static BackendReference create(Context context, BackendSpecification specification) {
    return new BackendReferenceImpl(context, specification);
  }

  /**
   * Connects to a store of the backend, once the backend is open. The connection gets a token of 32 random bytes in
   * base64url, and ends after its idle timeout without a call. The future fails with the failure of the backend,
   * unchanged, when it cannot be opened.
   *
   * @param storeName the name of the store, checked
   * @param idleTimeout how long the connection lives without a call
   * @return the new connection
   */
  Future<Connection> connect(String storeName, Duration idleTimeout);

  /**
   * Returns a live connection of the backend.
   *
   * @param token the token of the connection
   * @return the connection, or {@code null} when the token is not a live connection of the backend
   */
  Connection findConnection(String token);

  /**
   * @return the number of live connections of the backend
   */
  int getConnectionCount();

  /**
   * Sets what runs when no connection can use the backend any more: once the backend fails to open, or once its last
   * connection ends and it starts to close.
   *
   * @param handler the handler
   * @return this
   */
  BackendReference closeHandler(Handler<Void> handler);

  /**
   * Ends every connection, and closes the backend.
   *
   * @return done once the backend is closed
   */
  Future<Void> close();
}
