package dev.cloudeko.state.impl;

import dev.cloudeko.state.api.v1.Entry;
import dev.cloudeko.state.api.v1.GetEntryRequest;
import dev.cloudeko.state.connection.EntryKey;
import dev.cloudeko.state.driver.StoreEntry;
import io.vertx.core.Future;
import io.vertx.grpc.common.GrpcStatus;
import io.vertx.grpc.server.GrpcServerRequest;
import io.vertx.grpc.server.GrpcServerResponse;
import java.util.Optional;

/**
 * Handles {@code GetEntry}: answers the entry of a key, or {@code NOT_FOUND} when the key has none.
 */
final class GetEntryHandler extends StateHandler<GetEntryRequest, Entry> {

  @Override
  public void handle(GrpcServerRequest<GetEntryRequest, Entry> grpcRequest) {
    grpcRequest.handler(request -> getEntry(request, grpcRequest.response()));
  }

  private void getEntry(GetEntryRequest request, GrpcServerResponse<?, Entry> response) {
    String key = new EntryKey(request.getKey()).key();
    Future<Optional<StoreEntry>> entry = connection().getStore().get(key);
    entry.onSuccess(found -> endWithEntry(response, key, found));
    entry.onFailure(failure -> fail(response, failure));
  }

  private void endWithEntry(GrpcServerResponse<?, Entry> response, String key, Optional<StoreEntry> entry) {
    if (entry.isEmpty()) {
      response.status(GrpcStatus.NOT_FOUND).statusMessage("Key '" + key + "' has no entry.").end();
      return;
    }
    response.end(entry.get().toProtobuf());
  }
}
