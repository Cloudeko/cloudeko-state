package dev.cloudeko.state.impl;

import io.vertx.core.Handler;
import io.vertx.core.http.HttpHeaders;
import io.vertx.core.http.HttpServerRequest;
import io.vertx.core.http.HttpServerResponse;
import io.vertx.core.json.JsonObject;
import io.vertx.grpc.common.GrpcHeaderNames;
import io.vertx.grpc.common.GrpcStatus;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

abstract class SocketHandler implements Handler<HttpServerRequest> {

  private static final String GRPC_CONTENT_TYPE = "application/grpc";

  protected void fail(HttpServerRequest request, GrpcStatus status, int httpStatusCode, JsonObject body) {
    String contentType = request.getHeader(HttpHeaders.CONTENT_TYPE);
    String message = URLEncoder.encode(body.getString("message"), StandardCharsets.UTF_8).replace("+", "%20");
    HttpServerResponse response = request.response();
    response.putHeader(GrpcHeaderNames.GRPC_STATUS, Integer.toString(status.code));
    response.putHeader(GrpcHeaderNames.GRPC_MESSAGE, message);
    if (contentType != null && contentType.startsWith(GRPC_CONTENT_TYPE)) {
      response.putHeader(HttpHeaders.CONTENT_TYPE, contentType).end();
      return;
    }
    response.setStatusCode(httpStatusCode).putHeader(HttpHeaders.CONTENT_TYPE, "application/json")
        .end(body.toBuffer());
  }
}
