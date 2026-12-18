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

/**
 * A {@link StateClient} over one Vert.x gRPC client on the socket of the service. It sends the token of a store in the
 * gRPC metadata {@code authorization}, as {@code Bearer <TOKEN>} of its {@link TokenCredentials}. It keeps the stores it made until they close, to
 * disconnect them when it closes.
 */
public final class StateClientImpl implements StateClient {

  /**
   * The most bytes of a response: a page of entries can hold many values of up to 1 MiB each.
   */
  private static final long MAX_RESPONSE_SIZE = Integer.MAX_VALUE;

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
    this.client = GrpcClient.client(vertx, new GrpcClientOptions().setMaxMessageSize(MAX_RESPONSE_SIZE));
    this.address = SocketAddress.domainSocketAddress(options.getSocket());
  }

  @Override
  public Future<StateStore> connect(String name, ConnectOptions options) {
    StateStoreImpl store = new StateStoreImpl(this, name, Objects.requireNonNull(options, "options"));
    return store.connect().map(_ -> add(store));
  }

  @Override
  public Future<Void> close() {
    List<Future<Void>> disconnects = List.copyOf(stores).stream().map(StateStoreImpl::close).toList();
    return Future.join(disconnects).eventually(client::close).mapEmpty();
  }

  Vertx getVertx() {
    return vertx;
  }

  void forget(StateStoreImpl store) {
    stores.remove(store);
  }

  /**
   * Sends one call to the service, with the token of a connection when there is one.
   *
   * @param method the method of the service
   * @param request the request
   * @param token the token of the connection, or {@code null} for {@code Connect}
   * @return the response, or a {@link StateException} with the status and the message of the service
   */
  <Request, Response> Future<Response> send(ServiceMethod<Response, Request> method, Request request, String token) {
    return client.request(address, method)
        .map(grpcRequest -> withToken(grpcRequest, token))
        .compose(grpcRequest -> grpcRequest.send(request))
        .compose(this::readResponse);
  }

  private StateStore add(StateStoreImpl store) {
    stores.add(store);
    return store;
  }

  private <Request extends GrpcClientRequest<?, ?>> Request withToken(Request grpcRequest, String token) {
    if (token != null) {
      grpcRequest.headers().set(HttpHeaders.AUTHORIZATION, new TokenCredentials(token).toHttpAuthorization());
    }
    return grpcRequest;
  }

  /**
   * Reads the response of a call, and turns a status other than {@code OK} into a {@link StateException}.
   */
  private <Response> Future<Response> readResponse(GrpcClientResponse<?, Response> response) {
    return response.last().recover(failure -> Future.failedFuture(toStateException(response, failure)));
  }

  private Throwable toStateException(GrpcClientResponse<?, ?> response, Throwable failure) {
    if (!(failure instanceof InvalidStatusException)) {
      return failure;
    }
    return new StateException(response.status(), response.statusMessage());
  }
}
