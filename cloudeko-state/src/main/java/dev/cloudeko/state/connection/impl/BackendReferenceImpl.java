package dev.cloudeko.state.connection.impl;

import dev.cloudeko.state.connection.internal.BackendReference;
import dev.cloudeko.state.connection.internal.Connection;
import dev.cloudeko.state.driver.Backend;
import dev.cloudeko.state.driver.BackendSpecification;
import dev.cloudeko.state.driver.Store;
import io.vertx.core.AsyncResult;
import io.vertx.core.Context;
import io.vertx.core.Future;
import io.vertx.core.Handler;
import io.vertx.core.Promise;
import java.lang.System.Logger.Level;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The {@link BackendReference} that keeps its connections by token. A backend that opens on another context answers
 * on the context of the reference.
 */
public final class BackendReferenceImpl implements BackendReference {

  private static final System.Logger LOGGER = System.getLogger(BackendReferenceImpl.class.getName());

  private final Context context;
  private final Future<Backend> backend;
  private final Map<String, ConnectionImpl> connections = new HashMap<>();
  private Handler<Void> closeHandler;

  public BackendReferenceImpl(Context context, BackendSpecification specification) {
    this.context = context;
    Promise<Backend> promise = Promise.promise();
    specification.connect(context.owner()).onComplete(attempt -> context.runOnContext(_ -> promise.handle(attempt)));
    this.backend = promise.future();
    backend.onFailure(_ -> signalClose());
  }

  @Override
  public Future<Connection> connect(String storeName, Duration idleTimeout) {
    return backend.map(open -> add(open.store(storeName), storeName, idleTimeout));
  }

  @Override
  public Connection findConnection(String token) {
    return connections.get(token);
  }

  @Override
  public int getConnectionCount() {
    return connections.size();
  }

  @Override
  public BackendReference closeHandler(Handler<Void> handler) {
    this.closeHandler = handler;
    return this;
  }

  @Override
  public Future<Void> close() {
    List<ConnectionImpl> ending = List.copyOf(connections.values());
    connections.clear();
    ending.forEach(ConnectionImpl::cancelIdleTimer);
    signalClose();
    Future<Void> backendClose = backend.transform(this::closeIfOpen);
    return backendClose.onFailure(failure -> LOGGER.log(Level.WARNING, "A backend failed to close.", failure));
  }

  private void signalClose() {
    if (closeHandler != null) {
      closeHandler.handle(null);
    }
  }

  private Future<Void> closeIfOpen(AsyncResult<Backend> attempt) {
    return attempt.succeeded() ? attempt.result().close() : Future.succeededFuture();
  }

  private Connection add(Store store, String storeName, Duration idleTimeout) {
    ConnectionImpl connection = new ConnectionImpl(context.owner(), this, storeName, store, idleTimeout);
    connections.put(connection.getToken(), connection);
    connection.restartIdleTimer();
    return connection;
  }

  /**
   * Forgets a connection that ends, and closes the backend when it was the last.
   *
   * @param connection the connection
   * @return done once the backend is closed, or at once when it stays open
   */
  Future<Void> remove(ConnectionImpl connection) {
    if (connections.remove(connection.getToken()) == null || !connections.isEmpty()) {
      return Future.succeededFuture();
    }
    return close();
  }
}
