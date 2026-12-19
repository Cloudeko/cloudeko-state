package dev.cloudeko.state.impl;

import com.google.protobuf.util.Durations;
import dev.cloudeko.state.connection.internal.Connection;
import dev.cloudeko.state.driver.ConditionException;
import io.vertx.core.Handler;
import io.vertx.core.Vertx;
import io.vertx.grpc.common.GrpcStatus;
import io.vertx.grpc.server.GrpcServerRequest;
import io.vertx.grpc.server.GrpcServerResponse;
import io.vertx.grpc.server.StatusException;
import java.lang.System.Logger.Level;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

abstract class StateHandler<Request, Response> implements Handler<GrpcServerRequest<Request, Response>> {

  static final String EMPTY_ETAG = "Field 'condition.etag' must not be empty.";

  private static final System.Logger LOGGER = System.getLogger(StateHandler.class.getName());
  private static final String INTERNAL_MESSAGE = "The backend failed.";
  private static final int MAX_KEY_BYTES = 1024;

  protected Connection connection() {
    Connection connection = (Connection) UserLocal.KEY.get(Vertx.currentContext());
    connection.restartIdleTimer();
    return connection;
  }

  protected String checkKey(String key) {
    int length = key.getBytes(StandardCharsets.UTF_8).length;
    if (length == 0 || length > MAX_KEY_BYTES || key.startsWith("/") || key.endsWith("/") || key.contains("//")) {
      String message = "Field 'key' must be 1 to 1024 bytes of non-empty segments separated by '/', not '" + key + "'.";
      throw new StatusException(GrpcStatus.INVALID_ARGUMENT, message);
    }
    return key;
  }

  protected String checkPrefix(String prefix) {
    boolean isShort = prefix.getBytes(StandardCharsets.UTF_8).length <= MAX_KEY_BYTES;
    boolean isSegments = prefix.endsWith("/") && !prefix.startsWith("/") && !prefix.contains("//");
    if (!prefix.isEmpty() && !(isShort && isSegments)) {
      String message = "Field 'prefix' must be empty, or non-empty segments each followed by '/', not '" + prefix + "'.";
      throw new StatusException(GrpcStatus.INVALID_ARGUMENT, message);
    }
    return prefix;
  }

  protected String checkEtag(String etag) {
    if (etag.isEmpty()) {
      throw new StatusException(GrpcStatus.INVALID_ARGUMENT, EMPTY_ETAG);
    }
    return etag;
  }

  protected Duration readDuration(String field, com.google.protobuf.Duration duration) {
    if (!Durations.isValid(duration)) {
      throw new StatusException(GrpcStatus.INVALID_ARGUMENT, "Field '" + field + "' is not a duration.");
    }
    return Duration.ofSeconds(duration.getSeconds(), duration.getNanos());
  }

  protected void fail(GrpcServerResponse<?, ?> response, Throwable failure) {
    switch (failure) {
      case StatusException status -> response.fail(status);
      case ConditionException condition -> response.fail(new StatusException(GrpcStatus.ABORTED, condition.getMessage()));
      default -> {
        LOGGER.log(Level.WARNING, "A call failed.", failure);
        response.fail(new StatusException(GrpcStatus.INTERNAL, INTERNAL_MESSAGE));
      }
    }
  }
}
