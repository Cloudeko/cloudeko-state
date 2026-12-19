package dev.cloudeko.state.impl;

import dev.cloudeko.state.api.v1.DeleteEntriesRequest;
import dev.cloudeko.state.api.v1.DeleteEntriesResponse;
import io.vertx.core.Future;
import io.vertx.grpc.server.GrpcServerRequest;
import io.vertx.grpc.server.GrpcServerResponse;

final class DeleteEntriesHandler extends StateHandler<DeleteEntriesRequest, DeleteEntriesResponse> {

  @Override
  public void handle(GrpcServerRequest<DeleteEntriesRequest, DeleteEntriesResponse> grpcRequest) {
    GrpcServerResponse<DeleteEntriesRequest, DeleteEntriesResponse> response = grpcRequest.response();
    grpcRequest.handler(request -> {
      String prefix = checkPrefix(request.getPrefix());
      Future<Long> deletion = connection().getEntries().deleteAll(prefix);
      deletion.onSuccess(count -> response.end(DeleteEntriesResponse.newBuilder().setDeleted(count).build()));
      deletion.onFailure(failure -> fail(response, failure));
    });
  }
}
