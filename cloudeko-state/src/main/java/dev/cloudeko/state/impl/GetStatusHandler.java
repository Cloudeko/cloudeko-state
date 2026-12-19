package dev.cloudeko.state.impl;

import dev.cloudeko.state.api.v1.GetStatusRequest;
import dev.cloudeko.state.api.v1.GetStatusResponse;
import io.vertx.grpc.server.GrpcServerRequest;
import io.vertx.grpc.server.GrpcServerResponse;

final class GetStatusHandler extends StateHandler<GetStatusRequest, GetStatusResponse> {

  private final StateGrpcService service;

  GetStatusHandler(StateGrpcService service) {
    this.service = service;
  }

  @Override
  public void handle(GrpcServerRequest<GetStatusRequest, GetStatusResponse> grpcRequest) {
    GrpcServerResponse<GetStatusRequest, GetStatusResponse> response = grpcRequest.response();
    grpcRequest.handler(_ -> {
      GetStatusResponse.Builder status = GetStatusResponse.newBuilder().setVersion(Version.VERSION);
      status.setConnectionCount(service.getConnectionCount()).setBackendCount(service.getBackendCount());
      response.end(status.build());
    });
  }
}
