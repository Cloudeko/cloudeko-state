package dev.cloudeko.state.impl;

import dev.cloudeko.state.api.v1.ConnectRequest;
import dev.cloudeko.state.api.v1.Connection;
import dev.cloudeko.state.connection.IdleTimeout;
import dev.cloudeko.state.connection.StoreName;
import io.vertx.core.Future;
import io.vertx.grpc.server.GrpcServerRequest;
import io.vertx.grpc.server.GrpcServerResponse;
import java.time.Duration;

/**
 * Handles {@code Connect}: connects to a store, and answers the token of the connection. A backend that cannot be
 * opened fails the call with the status and the message of its driver, {@code UNAVAILABLE} or
 * {@code PERMISSION_DENIED}.
 */
final class ConnectHandler extends StateHandler<ConnectRequest, Connection> {

  private final StateGrpcService service;

  ConnectHandler(StateGrpcService service) {
    this.service = service;
  }

  @Override
  public void handle(GrpcServerRequest<ConnectRequest, Connection> grpcRequest) {
    grpcRequest.handler(request -> connect(request, grpcRequest.response()));
  }

  private void connect(ConnectRequest request, GrpcServerResponse<?, Connection> response) {
    String store = new StoreName(request.getStore()).name();
    Duration idleTimeout = new IdleTimeout(request).duration();
    Future<Connection> connection = service.connect(request, store, idleTimeout).map(open -> open.toProtobuf());
    connection.onSuccess(response::end);
    connection.onFailure(failure -> fail(response, failure));
  }
}
