package dev.cloudeko.state.impl;

import com.google.protobuf.util.Durations;
import dev.cloudeko.state.api.v1.ConnectRequest;
import dev.cloudeko.state.api.v1.Connection;
import io.vertx.core.Future;
import io.vertx.grpc.common.GrpcStatus;
import io.vertx.grpc.server.GrpcServerRequest;
import io.vertx.grpc.server.GrpcServerResponse;
import io.vertx.grpc.server.StatusException;
import java.time.Duration;
import java.util.regex.Pattern;

final class ConnectHandler extends StateHandler<ConnectRequest, Connection> {

  private static final Pattern STORE_NAME = Pattern.compile("[a-z][a-z0-9-]{0,62}");
  private static final Duration DEFAULT_IDLE_TIMEOUT = Duration.ofMinutes(15);
  private static final Duration MIN_IDLE_TIMEOUT = Duration.ofSeconds(10);
  private static final Duration MAX_IDLE_TIMEOUT = Duration.ofHours(24);

  private final StateGrpcService service;

  ConnectHandler(StateGrpcService service) {
    this.service = service;
  }

  @Override
  public void handle(GrpcServerRequest<ConnectRequest, Connection> grpcRequest) {
    GrpcServerResponse<ConnectRequest, Connection> response = grpcRequest.response();
    grpcRequest.handler(request -> {
      String store = request.getStore();
      if (!STORE_NAME.matcher(store).matches()) {
        String rule = "must be 1 to 63 lower-case letters, digits and '-', starting with a letter";
        throw new StatusException(GrpcStatus.INVALID_ARGUMENT, "Field 'store' " + rule + ", not '" + store + "'.");
      }
      Duration idleTimeout = request.hasIdleTimeout()
          ? readDuration("idle_timeout", request.getIdleTimeout())
          : DEFAULT_IDLE_TIMEOUT;
      if (idleTimeout.compareTo(MIN_IDLE_TIMEOUT) < 0 || idleTimeout.compareTo(MAX_IDLE_TIMEOUT) > 0) {
        String text = Durations.toString(request.getIdleTimeout());
        throw new StatusException(GrpcStatus.INVALID_ARGUMENT, "Field 'idle_timeout' must be 10s to 86400s, not "
            + text + ".");
      }
      Future<Connection> connection = service.connect(request, store, idleTimeout)
          .map(storeConnection -> storeConnection.toProtobuf());
      connection.onSuccess(response::end);
      connection.onFailure(failure -> fail(response, failure));
    });
  }
}
