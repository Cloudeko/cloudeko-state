package dev.cloudeko.state.sql.impl;

import dev.cloudeko.state.driver.Backend;
import dev.cloudeko.state.driver.BackendSpecification;
import dev.cloudeko.state.driver.Credentials;
import io.vertx.core.Future;
import io.vertx.core.Vertx;
import io.vertx.grpc.common.GrpcStatus;
import io.vertx.grpc.server.StatusException;
import io.vertx.jdbcclient.JDBCConnectOptions;
import io.vertx.jdbcclient.JDBCPool;
import io.vertx.sqlclient.Pool;
import io.vertx.sqlclient.PoolOptions;
import io.vertx.sqlclient.SqlConnectOptions;
import java.lang.System.Logger.Level;

/**
 * A SQL database and the credentials of its user. Opening it creates one pool of at most 8 connections, through the
 * Vert.x SQL client from the URL for a server, or through the JDBC client for SQLite, then applies the migrations
 * that the database lacks. A failure that the database names as a refusal of the credentials fails with
 * {@code PERMISSION_DENIED} and the message {@code Database '<URL>' refused the credentials of user '<USER>'.}, and any
 * other with {@code UNAVAILABLE} and {@code Database '<URL>' cannot be used.}. The database's own error goes only to
 * the log.
 *
 * @param database the database of the URL's scheme
 * @param url the URL in its normal form, such as {@code postgresql://db.example.com:5432/orders} or
 * {@code sqlite:/var/lib/cloudeko/state/orders.db}
 * @param credentials the username and the password
 */
public record SqlSpecification(SqlDatabase database, String url, Credentials credentials) implements
    BackendSpecification {

  private static final System.Logger LOGGER = System.getLogger(SqlSpecification.class.getName());
  private static final int MAX_POOL_SIZE = 8;

  @Override
  public Future<Backend> connect(Vertx vertx) {
    Pool pool;
    try {
      pool = createPool(vertx, new PoolOptions().setMaxSize(MAX_POOL_SIZE));
    } catch (RuntimeException failure) {
      LOGGER.log(Level.WARNING, () -> "Database '" + url + "' cannot be used.", failure);
      return Future.failedFuture(statusOf(failure));
    }
    Future<Void> schema = new SqlSchema(vertx, pool, database).migrate();
    Future<Backend> backend = schema.map(_ -> new SqlBackend(vertx, pool, database.dataDriver()));
    return backend.recover(failure -> fail(pool, failure));
  }

  /**
   * Fails the connect: logs the failure of the database, closes the pool, and fails with a status whose message names
   * the database and the user, never the text of the database.
   */
  private Future<Backend> fail(Pool pool, Throwable failure) {
    LOGGER.log(Level.WARNING, () -> "Database '" + url + "' cannot be used.", failure);
    StatusException status = statusOf(failure);
    return pool.close().transform(_ -> Future.failedFuture(status));
  }

  private StatusException statusOf(Throwable failure) {
    if (!database.isCredentialsRefused(failure)) {
      return new StatusException(GrpcStatus.UNAVAILABLE, "Database '" + url + "' cannot be used.");
    }
    String message = "Database '" + url + "' refused the credentials of user '" + credentials.username() + "'.";
    return new StatusException(GrpcStatus.PERMISSION_DENIED, message);
  }

  private Pool createPool(Vertx vertx, PoolOptions options) {
    if (database == SqlDatabase.SQLITE) {
      return JDBCPool.pool(vertx, new JDBCConnectOptions().setJdbcUrl("jdbc:" + url), options);
    }
    SqlConnectOptions connectOptions = SqlConnectOptions.fromUri(database.connectionUrl(url));
    connectOptions.setUser(credentials.username());
    if (credentials.password() != null) {
      connectOptions.setPassword(credentials.password());
    }
    return Pool.pool(vertx, connectOptions, options);
  }
}
