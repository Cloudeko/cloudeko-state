package dev.cloudeko.state.impl;

import dev.cloudeko.state.api.v1.GetStatusRequest;
import dev.cloudeko.state.api.v1.GetStatusResponse;
import io.vertx.grpc.server.GrpcServerRequest;

/**
 * Handles {@code GetStatus}: the version of the service, and how many connections and backends it has.
 */
final class GetStatusHandler extends StateHandler<GetStatusRequest, GetStatusResponse> {

  private final StateGrpcService service;

  GetStatusHandler(StateGrpcService service) {
    this.service = service;
  }

  @Override
  public void handle(GrpcServerRequest<GetStatusRequest, GetStatusResponse> grpcRequest) {
    grpcRequest.handler(_ -> grpcRequest.response().end(status()));
  }

  private GetStatusResponse status() {
    GetStatusResponse.Builder status = GetStatusResponse.newBuilder().setVersion(Version.VERSION);
    status.setConnectionCount(service.getConnectionCount()).setBackendCount(service.getBackendCount());
    return status.build();
  }
}
