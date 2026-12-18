package dev.cloudeko.state.impl;

import dev.cloudeko.state.api.v1.DeleteEntriesRequest;
import dev.cloudeko.state.api.v1.DeleteEntriesResponse;
import dev.cloudeko.state.connection.KeyPrefix;
import io.vertx.core.Future;
import io.vertx.grpc.server.GrpcServerRequest;
import io.vertx.grpc.server.GrpcServerResponse;

/**
 * Handles {@code DeleteEntries}: deletes every entry under a prefix, and answers how many it deleted.
 */
final class DeleteEntriesHandler extends StateHandler<DeleteEntriesRequest, DeleteEntriesResponse> {

  @Override
  public void handle(GrpcServerRequest<DeleteEntriesRequest, DeleteEntriesResponse> grpcRequest) {
    grpcRequest.handler(request -> deleteEntries(request, grpcRequest.response()));
  }

  private void deleteEntries(DeleteEntriesRequest request, GrpcServerResponse<?, DeleteEntriesResponse> response) {
    String prefix = new KeyPrefix(request.getPrefix()).prefix();
    Future<Long> count = connection().getStore().deleteAll(prefix);
    count.onSuccess(number -> response.end(DeleteEntriesResponse.newBuilder().setDeleted(number).build()));
    count.onFailure(failure -> fail(response, failure));
  }
}
