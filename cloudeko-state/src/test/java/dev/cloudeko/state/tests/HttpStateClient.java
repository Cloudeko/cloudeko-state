package dev.cloudeko.state.tests;

import io.vertx.core.Future;
import io.vertx.core.Vertx;
import io.vertx.core.buffer.Buffer;
import io.vertx.core.http.HttpClient;
import io.vertx.core.http.HttpClientRequest;
import io.vertx.core.http.HttpClientResponse;
import io.vertx.core.http.HttpHeaders;
import io.vertx.core.http.HttpMethod;
import io.vertx.core.http.RequestOptions;
import io.vertx.core.json.JsonObject;
import io.vertx.core.net.SocketAddress;
import io.vertx.ext.auth.authentication.TokenCredentials;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.TimeoutException;

public final class HttpStateClient {

  private static final Duration TIMEOUT = Duration.ofSeconds(30);

  private final HttpClient client;
  private final SocketAddress address;

  public HttpStateClient(Vertx vertx, String socket) {
    this.client = vertx.createHttpClient();
    this.address = SocketAddress.domainSocketAddress(socket);
  }

  public JsonResponse send(HttpMethod method, String uri, String token, JsonObject body) throws TimeoutException {
    String authorization = token == null ? null : new TokenCredentials(token).toHttpAuthorization();
    return sendAuthorization(method, uri, authorization, body);
  }

  public JsonResponse sendAuthorization(HttpMethod method, String uri, String authorization, JsonObject json)
      throws TimeoutException {
    RequestOptions options = new RequestOptions().setServer(address).setMethod(method).setURI(uri);
    options.putHeader(HttpHeaders.CONTENT_TYPE, "application/json");
    if (authorization != null) {
      options.putHeader(HttpHeaders.AUTHORIZATION, authorization);
    }
    HttpClientRequest request = client.request(options).await(TIMEOUT);
    Future<HttpClientResponse> response = json == null ? request.send() : request.send(json.toBuffer());
    Future<Buffer> body = response.compose(HttpClientResponse::body);
    return body.map(content -> new JsonResponse(response.result(), content)).await(TIMEOUT);
  }

  public Future<Void> close() {
    return client.close();
  }

  public record JsonResponse(int statusCode, String grpcMessage, JsonObject body) {

    JsonResponse(HttpClientResponse response, Buffer content) {
      String grpcMessage = response.getHeader("grpc-message");
      String message = grpcMessage == null ? null : URLDecoder.decode(grpcMessage, StandardCharsets.UTF_8);
      JsonObject body = content.length() == 0 ? new JsonObject() : content.toJsonObject();
      this(response.statusCode(), message, body);
    }
  }
}
