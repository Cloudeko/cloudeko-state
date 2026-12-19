package dev.cloudeko.state.client.impl;

import dev.cloudeko.state.client.ConnectOptions;
import dev.cloudeko.state.client.StateClient;
import dev.cloudeko.state.client.StateClientOptions;
import dev.cloudeko.state.client.StateException;
import dev.cloudeko.state.client.StateStore;
import io.vertx.core.Future;
import io.vertx.core.Vertx;
import io.vertx.core.http.HttpHeaders;
import io.vertx.core.net.SocketAddress;
import io.vertx.ext.auth.authentication.TokenCredentials;
import io.vertx.grpc.client.GrpcClient;
import io.vertx.grpc.client.GrpcClientOptions;
import io.vertx.grpc.client.GrpcClientRequest;
import io.vertx.grpc.client.GrpcClientResponse;
import io.vertx.grpc.client.InvalidStatusException;
import io.vertx.grpc.common.ServiceMethod;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class StateClientImpl implements StateClient {

  private static final long MAX_RESPONSE_BYTES = Integer.MAX_VALUE;

  private final Vertx vertx;
  private final GrpcClient client;
  private final SocketAddress address;
  private final Set<StateStoreImpl> stores = ConcurrentHashMap.newKeySet();

  public StateClientImpl(Vertx vertx, StateClientOptions options) {
    this.vertx = Objects.requireNonNull(vertx, "vertx");
    Objects.requireNonNull(options, "options");
    if (options.getSocket() == null) {
      throw new IllegalArgumentException("Field 'socket' is missing.");
    }
    this.client = GrpcClient.client(vertx, new GrpcClientOptions().setMaxMessageSize(MAX_RESPONSE_BYTES));
    this.address = SocketAddress.domainSocketAddress(options.getSocket());
  }

  @Override
  public Future<StateStore> connect(String name, ConnectOptions options) {
    StateStoreImpl store = new StateStoreImpl(this, name, Objects.requireNonNull(options, "options"));
    Future<Void> connection = store.connect();
    return connection.compose(_ -> {
      stores.add(store);
      return Future.succeededFuture(store);
    });
  }

  @Override
  public Future<Void> close() {
    List<Future<Void>> disconnects = List.copyOf(stores).stream().map(StateStoreImpl::close).toList();
    Future<Void> disconnection = Future.join(disconnects).mapEmpty();
    return disconnection.eventually(client::close);
  }

  Vertx getVertx() {
    return vertx;
  }

  void forget(StateStoreImpl store) {
    stores.remove(store);
  }

  <Request, Response> Future<Response> send(ServiceMethod<Response, Request> method, Request request, String token) {
    Future<GrpcClientRequest<Request, Response>> stream = client.request(address, method);
    Future<GrpcClientResponse<Request, Response>> response = stream.compose(grpcRequest -> {
      if (token != null) {
        grpcRequest.headers().set(HttpHeaders.AUTHORIZATION, new TokenCredentials(token).toHttpAuthorization());
      }
      return grpcRequest.send(request);
    });
    Future<Response> message = response.compose(GrpcClientResponse::last);
    return message.recover(failure -> {
      if (failure instanceof InvalidStatusException) {
        GrpcClientResponse<Request, Response> grpcResponse = response.result();
        return Future.failedFuture(new StateException(grpcResponse.status(), grpcResponse.statusMessage()));
      }
      return Future.failedFuture(failure);
    });
  }
}
