package dev.cloudeko.state.redis.impl;

import dev.cloudeko.state.driver.Backend;
import dev.cloudeko.state.driver.BackendSpecification;
import dev.cloudeko.state.driver.Credentials;
import io.vertx.core.Future;
import io.vertx.core.Vertx;
import io.vertx.grpc.common.GrpcStatus;
import io.vertx.grpc.server.StatusException;
import io.vertx.redis.client.Redis;
import io.vertx.redis.client.RedisConnection;
import io.vertx.redis.client.RedisOptions;
import java.lang.System.Logger.Level;
import java.util.Objects;

/**
 * A Redis server and the credentials of its user. Opening it creates one client with a pool of at most 8 connections,
 * and connects once, so that a server that cannot be reached or refuses the credentials fails at once. A reply of
 * {@code WRONGPASS}, {@code NOAUTH} or {@code NOPERM} is a refusal of the credentials, and fails with
 * {@code PERMISSION_DENIED} and {@code Redis server '<URL>' refused the credentials of user '<USER>'.}. Any other
 * failure fails with {@code UNAVAILABLE} and {@code Redis server '<URL>' cannot be used.}. The server's own error goes
 * only to the log.
 *
 * @param url the URL in its normal form, such as {@code redis://localhost:6379/0}
 * @param credentials the username and the password
 */
public record RedisSpecification(String url, Credentials credentials) implements BackendSpecification {

  private static final System.Logger LOGGER = System.getLogger(RedisSpecification.class.getName());
  private static final int MAX_POOL_SIZE = 8;
  private static final String DEFAULT_USER = "default";

  /**
   * The most elements of a reply, which the client also applies to the bytes of a value: a value of 1 MiB as JSON.
   */
  private static final int MAX_REPLY_LENGTH = 1024 * 1024;

  @Override
  public Future<Backend> connect(Vertx vertx) {
    RedisOptions options = new RedisOptions().setConnectionString(url).setMaxPoolSize(MAX_POOL_SIZE)
        .setMaxMultiLength(MAX_REPLY_LENGTH);
    if (credentials.username() != null) {
      options.setUser(credentials.username());
    }
    if (credentials.password() != null) {
      options.setPassword(credentials.password());
    }
    Redis client = Redis.createClient(vertx, options);
    Future<Backend> backend = client.connect().compose(RedisConnection::close).map(_ -> new RedisBackend(client));
    return backend.recover(failure -> fail(client, failure));
  }

  /**
   * Fails the connect: logs the failure of the server, closes the client, and fails with a status whose message names
   * the server and the user, never the text of the server.
   */
  private Future<Backend> fail(Redis client, Throwable failure) {
    LOGGER.log(Level.WARNING, () -> "Redis server '" + url + "' cannot be used.", failure);
    StatusException status = statusOf(failure);
    return client.close().transform(_ -> Future.failedFuture(status));
  }

  private StatusException statusOf(Throwable failure) {
    if (!isCredentialsRefused(String.valueOf(failure.getMessage()))) {
      return new StatusException(GrpcStatus.UNAVAILABLE, "Redis server '" + url + "' cannot be used.");
    }
    String user = Objects.requireNonNullElse(credentials.username(), DEFAULT_USER);
    String message = "Redis server '" + url + "' refused the credentials of user '" + user + "'.";
    return new StatusException(GrpcStatus.PERMISSION_DENIED, message);
  }

  private boolean isCredentialsRefused(String message) {
    return message.startsWith("WRONGPASS") || message.startsWith("NOAUTH") || message.startsWith("NOPERM");
  }
}
