package dev.cloudeko.state.connection.impl;

import dev.cloudeko.state.connection.internal.BackendReference;
import dev.cloudeko.state.connection.internal.Connection;
import dev.cloudeko.state.driver.Backend;
import dev.cloudeko.state.driver.BackendSpecification;
import dev.cloudeko.state.driver.Store;
import io.vertx.core.Context;
import io.vertx.core.Future;
import io.vertx.core.Handler;
import io.vertx.core.Promise;
import java.lang.System.Logger.Level;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class BackendReferenceImpl implements BackendReference {

  private static final System.Logger LOGGER = System.getLogger(BackendReferenceImpl.class.getName());

  private final Context context;
  private final Future<Backend> backend;
  private final Map<String, Connection> connections = new HashMap<>();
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
    return backend.compose(openBackend -> {
      Store store = openBackend.getStore(storeName);
      ConnectionImpl connection = new ConnectionImpl(context.owner(), storeName, store, idleTimeout);
      connections.put(connection.getToken(), connection);
      connection.getEnd().onComplete(_ -> {
        if (connections.remove(connection.getToken()) != null && connections.isEmpty()) {
          close();
        }
      });
      connection.restartIdleTimer();
      return Future.succeededFuture(connection);
    });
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
    List<Connection> liveConnections = List.copyOf(connections.values());
    connections.clear();
    liveConnections.forEach(Connection::close);
    signalClose();
    Future<Void> closing = backend.transform(attempt -> attempt.succeeded() ? attempt.result().close()
        : Future.succeededFuture());
    return closing.onFailure(failure -> LOGGER.log(Level.WARNING, "A backend failed to close.", failure));
  }

  private void signalClose() {
    if (closeHandler != null) {
      closeHandler.handle(null);
    }
  }
}
