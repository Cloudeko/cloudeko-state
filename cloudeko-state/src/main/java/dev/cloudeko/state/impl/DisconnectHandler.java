package dev.cloudeko.state.impl;

import dev.cloudeko.state.api.v1.DisconnectRequest;
import dev.cloudeko.state.api.v1.DisconnectResponse;
import io.vertx.core.Future;
import io.vertx.grpc.server.GrpcServerRequest;
import io.vertx.grpc.server.GrpcServerResponse;

/**
 * Handles {@code Disconnect}: ends the connection of the call.
 */
final class DisconnectHandler extends StateHandler<DisconnectRequest, DisconnectResponse> {

  @Override
  public void handle(GrpcServerRequest<DisconnectRequest, DisconnectResponse> grpcRequest) {
    grpcRequest.handler(_ -> disconnect(grpcRequest.response()));
  }

  private void disconnect(GrpcServerResponse<?, DisconnectResponse> response) {
    Future<Void> close = connection().close();
    close.onSuccess(_ -> response.end(DisconnectResponse.getDefaultInstance()));
    close.onFailure(failure -> fail(response, failure));
  }
}
