package dev.cloudeko.state.client.impl;

import com.google.protobuf.Empty;
import com.google.protobuf.util.Durations;
import dev.cloudeko.state.api.v1.ConnectRequest;
import dev.cloudeko.state.api.v1.Connection;
import dev.cloudeko.state.api.v1.DisconnectRequest;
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
import java.util.function.Predicate;

/**
 * A store's connection: the token that the service gave it. When a call fails with {@code UNAUTHENTICATED}, or finds
 * that the last connect failed, it connects again with its options and repeats the call once. Calls that need a new
 * connection at the same time share it.
 */
final class StoreConnection {

  private static final String MEMORY_FIELDS = "Fields 'url', 'username' and 'password' must not be set for the driver"
      + " 'MEMORY'.";
  private static final Predicate<Throwable> IS_UNAUTHENTICATED = failure -> failure instanceof StateException exception
      && exception.getStatus() == GrpcStatus.UNAUTHENTICATED;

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

  synchronized Future<Void> connect() {
    try {
      ConnectRequest request = readConnectRequest();
      token = client.send(StateServiceGrpcClient.Connect, request, null).map(Connection::getToken);
    } catch (IllegalArgumentException failure) {
      token = Future.failedFuture(failure);
    }
    return token.mapEmpty();
  }

  Future<Void> close() {
    Future<String> lastToken;
    synchronized (this) {
      isOpen = false;
      lastToken = token;
    }
    ServiceMethod<Empty, DisconnectRequest> disconnect = StateServiceGrpcClient.Disconnect;
    DisconnectRequest request = DisconnectRequest.getDefaultInstance();
    Future<Empty> disconnection = lastToken.compose(liveToken -> client.send(disconnect, request, liveToken));
    Future<Empty> closing = disconnection.recover(failure -> IS_UNAUTHENTICATED.test(failure)
        ? Future.succeededFuture()
        : Future.failedFuture(failure));
    return closing.mapEmpty();
  }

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
    if (!IS_UNAUTHENTICATED.test(failure)) {
      return Future.failedFuture(failure);
    }
    Future<String> newToken = connectAgain(staleToken);
    return newToken.compose(liveToken -> client.send(method, request, liveToken));
  }

  private synchronized Future<String> connectAgain(Future<String> staleToken) {
    if (token == staleToken) {
      connect();
    }
    return token;
  }

  private ConnectRequest readConnectRequest() {
    if (options.getDriver() == null) {
      throw new IllegalArgumentException("Field 'driver' is missing.");
    }
    ConnectRequest.Builder request = ConnectRequest.newBuilder().setStore(name);
    if (options.getIdleTimeout() != null) {
      request.setIdleTimeout(Durations.fromMillis(options.getIdleTimeout()));
    }
    String username = Objects.requireNonNullElse(options.getUsername(), "");
    String password = Objects.requireNonNullElse(options.getPassword(), "");
    return switch (options.getDriver()) {
      case MEMORY -> {
        if (options.getUrl() != null || options.getUsername() != null || options.getPassword() != null) {
          throw new IllegalArgumentException(MEMORY_FIELDS);
        }
        yield request.setMemory(MemoryDriver.getDefaultInstance()).build();
      }
      case REDIS -> {
        RedisDriver.Builder redis = RedisDriver.newBuilder().setUrl(readUrl());
        yield request.setRedis(redis.setUsername(username).setPassword(password)).build();
      }
      case SQL -> {
        SqlDriver.Builder sql = SqlDriver.newBuilder().setUrl(readUrl());
        yield request.setSql(sql.setUsername(username).setPassword(password)).build();
      }
    };
  }

  private String readUrl() {
    if (options.getUrl() == null) {
      throw new IllegalArgumentException("Field 'url' is missing.");
    }
    return options.getUrl();
  }
}
