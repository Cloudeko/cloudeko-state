package dev.cloudeko.state.impl;

import io.vertx.core.Handler;
import io.vertx.core.http.HttpMethod;
import io.vertx.core.http.HttpServerRequest;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
import io.vertx.grpc.common.GrpcStatus;

final class ConditionQueryHandler extends SocketHandler {

  private static final String ETAG_PARAMETER = "condition.etag";
  private static final int BAD_REQUEST = 400;

  private final Handler<HttpServerRequest> next;

  ConditionQueryHandler(Handler<HttpServerRequest> next) {
    this.next = next;
  }

  @Override
  public void handle(HttpServerRequest request) {
    if (request.method() == HttpMethod.DELETE && request.params().getAll(ETAG_PARAMETER).contains("")) {
      JsonObject body = new JsonObject().put("code", GrpcStatus.INVALID_ARGUMENT.code).put("message",
          StateHandler.EMPTY_ETAG).put("details", new JsonArray());
      fail(request, GrpcStatus.INVALID_ARGUMENT, BAD_REQUEST, body);
      return;
    }
    next.handle(request);
  }
}
