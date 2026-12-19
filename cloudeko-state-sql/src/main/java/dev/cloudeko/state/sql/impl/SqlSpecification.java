package dev.cloudeko.state.sql.impl;

import dev.cloudeko.state.driver.Backend;
import dev.cloudeko.state.driver.BackendSpecification;
import dev.cloudeko.state.driver.Credentials;
import io.vertx.core.Future;
import io.vertx.core.Vertx;
import io.vertx.grpc.common.GrpcStatus;
import io.vertx.grpc.server.StatusException;
import io.vertx.sqlclient.Pool;
import io.vertx.sqlclient.PoolOptions;
import java.lang.System.Logger.Level;

public record SqlSpecification(SqlDatabase database, String url, Credentials credentials) implements
    BackendSpecification {

  private static final System.Logger LOGGER = System.getLogger(SqlSpecification.class.getName());
  private static final int MAX_POOL_SIZE = 8;

  @Override
  public Future<Backend> connect(Vertx vertx) {
    Pool pool;
    try {
      pool = database.createPool(vertx, url, credentials, new PoolOptions().setMaxSize(MAX_POOL_SIZE));
    } catch (RuntimeException failure) {
      LOGGER.log(Level.WARNING, () -> "Database '" + url + "' cannot be used.", failure);
      return Future.failedFuture(toStatus(failure));
    }
    Future<Void> schema = new SqlSchema(vertx, pool, database).migrate();
    Future<Backend> backend = schema.map(_ -> new SqlBackend(vertx, pool, database.dataDriver()));
    String message = "Database '" + url + "' cannot be used.";
    backend.onFailure(failure -> LOGGER.log(Level.WARNING, message, failure));
    Future<Void> cleanup = backend.transform(attempt -> attempt.failed() ? pool.close() : Future.succeededFuture());
    return cleanup.transform(_ -> backend.failed() ? Future.failedFuture(toStatus(backend.cause())) : backend);
  }

  private StatusException toStatus(Throwable failure) {
    if (!database.isCredentialsRefused(failure)) {
      return new StatusException(GrpcStatus.UNAVAILABLE, "Database '" + url + "' cannot be used.");
    }
    String message = "Database '" + url + "' refused the credentials of user '" + credentials.username() + "'.";
    return new StatusException(GrpcStatus.PERMISSION_DENIED, message);
  }
}
