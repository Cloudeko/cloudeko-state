package dev.cloudeko.state.impl;

import dev.cloudeko.state.api.v1.Entry;
import dev.cloudeko.state.api.v1.GetEntryRequest;
import dev.cloudeko.state.driver.StoreEntry;
import io.vertx.core.Future;
import io.vertx.grpc.common.GrpcStatus;
import io.vertx.grpc.server.GrpcServerRequest;
import io.vertx.grpc.server.GrpcServerResponse;
import io.vertx.grpc.server.StatusException;
import java.util.Optional;

final class GetEntryHandler extends StateHandler<GetEntryRequest, Entry> {

  @Override
  public void handle(GrpcServerRequest<GetEntryRequest, Entry> grpcRequest) {
    GrpcServerResponse<GetEntryRequest, Entry> response = grpcRequest.response();
    grpcRequest.handler(request -> {
      String key = checkKey(request.getKey());
      Future<Optional<StoreEntry>> lookup = connection().getEntries().get(key);
      Future<Entry> entry = lookup.map(match -> {
        if (match.isEmpty()) {
          throw new StatusException(GrpcStatus.NOT_FOUND, "Key '" + key + "' has no entry.");
        }
        return match.get().toProtobuf();
      });
      entry.onSuccess(response::end);
      entry.onFailure(failure -> fail(response, failure));
    });
  }
}
