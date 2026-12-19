package dev.cloudeko.state.impl;

import com.google.protobuf.Empty;
import dev.cloudeko.state.api.v1.DisconnectRequest;
import io.vertx.core.Future;
import io.vertx.grpc.server.GrpcServerRequest;
import io.vertx.grpc.server.GrpcServerResponse;

final class DisconnectHandler extends StateHandler<DisconnectRequest, Empty> {

  @Override
  public void handle(GrpcServerRequest<DisconnectRequest, Empty> grpcRequest) {
    GrpcServerResponse<DisconnectRequest, Empty> response = grpcRequest.response();
    grpcRequest.handler(_ -> {
      Future<Void> close = connection().close();
      close.onSuccess(_ -> response.end(Empty.getDefaultInstance()));
      close.onFailure(failure -> fail(response, failure));
    });
  }
}
