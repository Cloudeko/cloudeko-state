package dev.cloudeko.state.impl;

import dev.cloudeko.state.api.v1.StateServiceGrpcService;
import io.vertx.core.Future;
import io.vertx.core.Handler;
import io.vertx.core.Vertx;
import io.vertx.core.http.HttpHeaders;
import io.vertx.core.http.HttpMethod;
import io.vertx.core.http.HttpServerRequest;
import io.vertx.core.json.JsonObject;
import io.vertx.ext.auth.User;
import io.vertx.ext.auth.authentication.AuthenticationProvider;
import io.vertx.ext.auth.authentication.CredentialValidationException;
import io.vertx.ext.auth.authentication.TokenCredentials;
import io.vertx.grpc.common.GrpcStatus;

final class AuthenticationHandler extends SocketHandler {

  private static final String BEARER_SCHEME = "Bearer ";
  private static final String GRPC_CONNECT_PATH = "/" + StateServiceGrpcService.SERVICE_NAME.fullyQualifiedName()
      + "/Connect";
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
    String path = request.path();
    if (request.method() == HttpMethod.POST && path.equals(HTTP_CONNECT_PATH) || path.equals(GRPC_CONNECT_PATH)) {
      next.handle(request);
      return;
    }
    String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
    int schemeLength = BEARER_SCHEME.length();
    boolean isBearer = authorization != null && authorization.regionMatches(true, 0, BEARER_SCHEME, 0, schemeLength);
    String token = isBearer ? authorization.substring(schemeLength).strip() : "";
    Future<User> user = token.isEmpty()
        ? Future.failedFuture(new CredentialValidationException(NO_TOKEN))
        : authentication.authenticate(new TokenCredentials(token));
    user.onSuccess(connection -> {
      UserLocal.KEY.put(Vertx.currentContext(), connection);
      next.handle(request);
    });
    user.onFailure(failure -> {
      String message = failure.getMessage();
      JsonObject body = new JsonObject().put("code", GrpcStatus.UNAUTHENTICATED.code).put("message", message);
      fail(request, GrpcStatus.UNAUTHENTICATED, UNAUTHORIZED, body);
    });
  }
}
