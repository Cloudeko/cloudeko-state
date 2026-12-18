package dev.cloudeko.state.impl;

import dev.cloudeko.state.api.v1.ListEntriesRequest;
import dev.cloudeko.state.api.v1.ListEntriesResponse;
import dev.cloudeko.state.connection.KeyPrefix;
import dev.cloudeko.state.connection.PageSize;
import dev.cloudeko.state.connection.PageToken;
import dev.cloudeko.state.driver.Page;
import dev.cloudeko.state.driver.StoreEntry;
import io.vertx.core.Future;
import io.vertx.grpc.server.GrpcServerRequest;
import io.vertx.grpc.server.GrpcServerResponse;
import java.util.List;

/**
 * Handles {@code ListEntries}: answers a page of the entries under a prefix, in the order of their keys, with the
 * token of the next page when there is one.
 */
final class ListEntriesHandler extends StateHandler<ListEntriesRequest, ListEntriesResponse> {

  @Override
  public void handle(GrpcServerRequest<ListEntriesRequest, ListEntriesResponse> grpcRequest) {
    grpcRequest.handler(request -> listEntries(request, grpcRequest.response()));
  }

  private void listEntries(ListEntriesRequest request, GrpcServerResponse<?, ListEntriesResponse> response) {
    KeyPrefix prefix = new KeyPrefix(request.getPrefix());
    int size = new PageSize(request.getPageSize()).size();
    String lastKey = new PageToken(request.getPageToken(), prefix).lastKey();
    Future<Page> page = connection().getStore().list(prefix.prefix(), size, lastKey);
    page.onSuccess(entries -> response.end(toResponse(entries)));
    page.onFailure(failure -> fail(response, failure));
  }

  private ListEntriesResponse toResponse(Page page) {
    List<StoreEntry> entries = page.entries();
    ListEntriesResponse.Builder response = ListEntriesResponse.newBuilder();
    entries.forEach(entry -> response.addEntries(entry.toProtobuf()));
    if (page.hasMore() && !entries.isEmpty()) {
      response.setNextPageToken(new PageToken(entries.getLast().key()).encode());
    }
    return response.build();
  }
}
