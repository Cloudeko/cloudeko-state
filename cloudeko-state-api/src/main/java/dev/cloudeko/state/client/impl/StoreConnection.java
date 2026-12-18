package dev.cloudeko.state.client.impl;

import com.google.protobuf.util.Durations;
import dev.cloudeko.state.api.v1.ConnectRequest;
import dev.cloudeko.state.api.v1.Connection;
import dev.cloudeko.state.api.v1.DisconnectRequest;
import dev.cloudeko.state.api.v1.DisconnectResponse;
import dev.cloudeko.state.api.v1.MemoryDriver;
import dev.cloudeko.state.api.v1.RedisDriver;
import dev.cloudeko.state.api.v1.SqlDriver;
import dev.cloudeko.state.api.v1.StateServiceGrpcClient;
import dev.cloudeko.state.client.ConnectOptions;
import dev.cloudeko.state.client.StateException;
import io.vertx.core.Future;
import io.vertx.grpc.common.GrpcStatus;
import io.vertx.grpc.common.ServiceMethod;
import java.util.Objects;

/**
 * The connection of a store: the token that the service gave it. It keeps the {@link ConnectOptions} it was given,
 * and reads them again each time it connects. A call that fails with {@code UNAUTHENTICATED}, or that finds the last
 * connect failed, connects again and runs once more. Calls that need a new connection at the same time share it.
 */
final class StoreConnection {

  private static final String MEMORY_FIELDS = "Fields 'url', 'username' and 'password' must not be set for the driver"
      + " 'MEMORY'.";

  private final StateClientImpl client;
  private final String name;
  private final ConnectOptions options;
  private Future<String> token;
  private boolean isOpen = true;

  StoreConnection(StateClientImpl client, String name, ConnectOptions options) {
    this.client = client;
    this.name = name;
    this.options = options;
  }

  /**
   * Opens the first connection.
   *
   * @return done once the service returned the token, or the failure of {@code Connect}
   */
  synchronized Future<Void> connect() {
    try {
      ConnectRequest request = connectRequest();
      token = client.send(StateServiceGrpcClient.Connect, request, null).map(Connection::getToken);
    } catch (IllegalArgumentException invalid) {
      token = Future.failedFuture(invalid);
    }
    return token.mapEmpty();
  }

  /**
   * Ends the connection. A connection that the service ended already closes as well.
   *
   * @return done once the service ended the connection
   */
  Future<Void> close() {
    Future<String> lastToken;
    synchronized (this) {
      isOpen = false;
      lastToken = token;
    }
    Future<Void> disconnect = lastToken.compose(this::disconnect).mapEmpty();
    return disconnect.recover(this::ignoreUnauthenticated);
  }

  /**
   * Sends a call with the token of the connection.
   *
   * @param method the method of the service
   * @param request the request
   * @return the response, or a {@link StateException} with the status and the message of the service
   */
  <Request, Response> Future<Response> send(ServiceMethod<Response, Request> method, Request request) {
    Future<String> sendToken;
    synchronized (this) {
      if (!isOpen) {
        return Future.failedFuture(new IllegalStateException("Store '" + name + "' is closed."));
      }
      sendToken = token.failed() ? connectAgain(token) : token;
    }
    Future<Response> response = sendToken.compose(liveToken -> client.send(method, request, liveToken));
    return response.recover(failure -> resend(method, request, failure, sendToken));
  }

  private <Request, Response> Future<Response> resend(ServiceMethod<Response, Request> method, Request request,
      Throwable failure, Future<String> staleToken) {
    Future<String> newToken = reconnect(failure, staleToken);
    return newToken.compose(liveToken -> client.send(method, request, liveToken));
  }

  private Future<DisconnectResponse> disconnect(String liveToken) {
    return client.send(StateServiceGrpcClient.Disconnect, DisconnectRequest.getDefaultInstance(), liveToken);
  }

  private Future<String> reconnect(Throwable failure, Future<String> staleToken) {
    if (!hasStatus(failure, GrpcStatus.UNAUTHENTICATED)) {
      return Future.failedFuture(failure);
    }
    return connectAgain(staleToken);
  }

  private synchronized Future<String> connectAgain(Future<String> staleToken) {
    if (token == staleToken) {
      connect();
    }
    return token;
  }

  private ConnectRequest connectRequest() {
    if (options.getDriver() == null) {
      throw new IllegalArgumentException("Field 'driver' is missing.");
    }
    ConnectRequest.Builder request = ConnectRequest.newBuilder().setStore(name);
    if (options.getIdleTimeout() != null) {
      request.setIdleTimeout(Durations.fromMillis(options.getIdleTimeout()));
    }
    return switch (options.getDriver()) {
      case MEMORY -> request.setMemory(memoryDriver()).build();
      case REDIS -> request.setRedis(redisDriver()).build();
      case SQL -> request.setSql(sqlDriver()).build();
    };
  }

  private MemoryDriver memoryDriver() {
    if (options.getUrl() != null || options.getUsername() != null || options.getPassword() != null) {
      throw new IllegalArgumentException(MEMORY_FIELDS);
    }
    return MemoryDriver.getDefaultInstance();
  }

  private RedisDriver redisDriver() {
    return RedisDriver.newBuilder().setUrl(url()).setUsername(username()).setPassword(password()).build();
  }

  private SqlDriver sqlDriver() {
    return SqlDriver.newBuilder().setUrl(url()).setUsername(username()).setPassword(password()).build();
  }

  private String url() {
    if (options.getUrl() == null) {
      throw new IllegalArgumentException("Field 'url' is missing.");
    }
    return options.getUrl();
  }

  private String username() {
    return Objects.requireNonNullElse(options.getUsername(), "");
  }

  private String password() {
    return Objects.requireNonNullElse(options.getPassword(), "");
  }

  private Future<Void> ignoreUnauthenticated(Throwable failure) {
    return hasStatus(failure, GrpcStatus.UNAUTHENTICATED) ? Future.succeededFuture() : Future.failedFuture(failure);
  }

  private boolean hasStatus(Throwable failure, GrpcStatus status) {
    return failure instanceof StateException exception && exception.getStatus() == status;
  }
}
