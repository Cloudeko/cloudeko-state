package dev.cloudeko.state.impl;

import dev.cloudeko.state.api.v1.ListEntriesRequest;
import dev.cloudeko.state.api.v1.ListEntriesResponse;
import dev.cloudeko.state.connection.internal.Page;
import io.vertx.core.Future;
import io.vertx.grpc.common.GrpcStatus;
import io.vertx.grpc.server.GrpcServerRequest;
import io.vertx.grpc.server.GrpcServerResponse;
import io.vertx.grpc.server.StatusException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

final class ListEntriesHandler extends StateHandler<ListEntriesRequest, ListEntriesResponse> {

  private static final int DEFAULT_PAGE_SIZE = 100;
  private static final int MAX_PAGE_SIZE = 1000;

  @Override
  public void handle(GrpcServerRequest<ListEntriesRequest, ListEntriesResponse> grpcRequest) {
    GrpcServerResponse<ListEntriesRequest, ListEntriesResponse> response = grpcRequest.response();
    grpcRequest.handler(request -> {
      String prefix = checkPrefix(request.getPrefix());
      int size = request.getPageSize();
      if (size < 0 || size > MAX_PAGE_SIZE) {
        throw new StatusException(GrpcStatus.INVALID_ARGUMENT, "Field 'page_size' must be 0 to 1000, not " + size
            + ".");
      }
      String lastKey = readLastKey(request.getPageToken(), prefix);
      Future<Page> page = connection().getEntries().list(prefix, lastKey, size == 0 ? DEFAULT_PAGE_SIZE : size);
      Future<ListEntriesResponse> entries = page.map(Page::toProtobuf);
      entries.onSuccess(response::end);
      entries.onFailure(failure -> fail(response, failure));
    });
  }

  private String readLastKey(String token, String prefix) {
    if (token.isEmpty()) {
      return null;
    }
    String key;
    try {
      key = checkKey(new String(Base64.getUrlDecoder().decode(token), StandardCharsets.UTF_8));
    } catch (IllegalArgumentException | StatusException failure) {
      key = null;
    }
    if (key == null || !key.startsWith(prefix)) {
      String message = "Field 'page_token' is not a token of a page of prefix '" + prefix + "'.";
      throw new StatusException(GrpcStatus.INVALID_ARGUMENT, message);
    }
    return key;
  }
}
