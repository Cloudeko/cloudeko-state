package dev.cloudeko.state.impl;

import dev.cloudeko.state.api.v1.StateServiceGrpcService;
import io.vertx.core.Handler;
import io.vertx.core.Vertx;
import io.vertx.core.http.HttpHeaders;
import io.vertx.core.http.HttpMethod;
import io.vertx.core.http.HttpServerRequest;
import io.vertx.core.http.HttpServerResponse;
import io.vertx.core.json.JsonObject;
import io.vertx.ext.auth.User;
import io.vertx.ext.auth.authentication.AuthenticationProvider;
import io.vertx.ext.auth.authentication.TokenCredentials;
import io.vertx.grpc.common.GrpcHeaderNames;
import io.vertx.grpc.common.GrpcStatus;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * Authenticates the caller of each call by the bearer token of its {@code Authorization} header, puts its {@link User}
 * on the context of the call, under {@link UserLocal#KEY}, and passes the call on. {@code Connect} alone needs no
 * token, and passes on as it is. The scheme {@code Bearer} is read in any case. A call
 * without a token, or whose token the provider refuses, gets the status {@code UNAUTHENTICATED} with the reason: over
 * gRPC as {@code grpc-status 16}, and over HTTP/JSON as HTTP 401 with a JSON body of the {@code code} and the
 * {@code message}. The provider must answer at once, so that the call is passed on before its body arrives.
 */
final class AuthenticationHandler implements Handler<HttpServerRequest> {

  private static final String BEARER_SCHEME = "Bearer ";
  private static final String SERVICE_PATH = "/" + StateServiceGrpcService.SERVICE_NAME.fullyQualifiedName() + "/";
  private static final String GRPC_CONNECT_PATH = SERVICE_PATH + "Connect";
  private static final String HTTP_CONNECT_PATH = "/v1/connections";
  private static final int UNAUTHORIZED = 401;
  private static final String NO_TOKEN = "The call has no 'Authorization: Bearer' token: connect first.";

  private final AuthenticationProvider authentication;
  private final Handler<HttpServerRequest> next;

  AuthenticationHandler(AuthenticationProvider authentication, Handler<HttpServerRequest> next) {
    this.authentication = authentication;
    this.next = next;
  }

  @Override
  public void handle(HttpServerRequest request) {
    if (!needsToken(request)) {
      next.handle(request);
      return;
    }
    String token = readToken(request);
    if (token == null) {
      refuse(request, NO_TOKEN);
      return;
    }
    authentication.authenticate(new TokenCredentials(token))
        .onSuccess(user -> pass(request, user))
        .onFailure(failure -> refuse(request, failure.getMessage()));
  }

  private boolean needsToken(HttpServerRequest request) {
    String path = request.path();
    boolean isHttpConnect = request.method() == HttpMethod.POST && path.equals(HTTP_CONNECT_PATH);
    return !isHttpConnect && !path.equals(GRPC_CONNECT_PATH);
  }

  private String readToken(HttpServerRequest request) {
    String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
    if (authorization == null || !authorization.regionMatches(true, 0, BEARER_SCHEME, 0, BEARER_SCHEME.length())) {
      return null;
    }
    String token = authorization.substring(BEARER_SCHEME.length()).strip();
    return token.isEmpty() ? null : token;
  }

  private void pass(HttpServerRequest request, User user) {
    UserLocal.KEY.put(Vertx.currentContext(), user);
    next.handle(request);
  }

  private void refuse(HttpServerRequest request, String message) {
    String contentType = request.getHeader(HttpHeaders.CONTENT_TYPE);
    String grpcMessage = URLEncoder.encode(message, StandardCharsets.UTF_8).replace("+", "%20");
    HttpServerResponse response = request.response();
    response.putHeader(GrpcHeaderNames.GRPC_STATUS, Integer.toString(GrpcStatus.UNAUTHENTICATED.code));
    response.putHeader(GrpcHeaderNames.GRPC_MESSAGE, grpcMessage);
    if (contentType != null && contentType.startsWith("application/grpc")) {
      response.putHeader(HttpHeaders.CONTENT_TYPE, contentType).end();
      return;
    }
    JsonObject body = new JsonObject().put("code", GrpcStatus.UNAUTHENTICATED.code).put("message", message);
    response.setStatusCode(UNAUTHORIZED).putHeader(HttpHeaders.CONTENT_TYPE, "application/json")
        .end(body.toBuffer());
  }
}
