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

public record RedisSpecification(String url, Credentials credentials) implements BackendSpecification {

  private static final System.Logger LOGGER = System.getLogger(RedisSpecification.class.getName());
  private static final int MAX_POOL_SIZE = 8;
  private static final String DEFAULT_USER = "default";
  private static final int MAX_MULTI_LENGTH = 1024 * 1024;

  @Override
  public Future<Backend> connect(Vertx vertx) {
    RedisOptions options = new RedisOptions().setConnectionString(url).setMaxPoolSize(MAX_POOL_SIZE)
        .setMaxMultiLength(MAX_MULTI_LENGTH);
    if (credentials.username() != null) {
      options.setUser(credentials.username());
    }
    if (credentials.password() != null) {
      options.setPassword(credentials.password());
    }
    Redis client = Redis.createClient(vertx, options);
    Future<Void> check = client.connect().compose(RedisConnection::close);
    Future<Backend> backend = check.map(_ -> new RedisBackend(client));
    String message = "Redis server '" + url + "' cannot be used.";
    backend.onFailure(failure -> LOGGER.log(Level.WARNING, message, failure));
    Future<Void> cleanup = backend.transform(attempt -> attempt.failed() ? client.close() : Future.succeededFuture());
    return cleanup.transform(_ -> backend.failed() ? Future.failedFuture(toStatus(backend.cause())) : backend);
  }

  private StatusException toStatus(Throwable failure) {
    String serverMessage = String.valueOf(failure.getMessage());
    boolean isCredentialsRefused = serverMessage.startsWith("WRONGPASS") || serverMessage.startsWith("NOAUTH")
        || serverMessage.startsWith("NOPERM");
    if (!isCredentialsRefused) {
      return new StatusException(GrpcStatus.UNAVAILABLE, "Redis server '" + url + "' cannot be used.");
    }
    String user = Objects.requireNonNullElse(credentials.username(), DEFAULT_USER);
    String message = "Redis server '" + url + "' refused the credentials of user '" + user + "'.";
    return new StatusException(GrpcStatus.PERMISSION_DENIED, message);
  }
}
