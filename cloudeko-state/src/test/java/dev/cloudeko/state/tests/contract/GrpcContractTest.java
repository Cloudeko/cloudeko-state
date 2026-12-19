package dev.cloudeko.state.tests.contract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import dev.cloudeko.state.api.v1.ConnectRequest;
import dev.cloudeko.state.api.v1.Connection;
import dev.cloudeko.state.api.v1.GetStatusRequest;
import dev.cloudeko.state.api.v1.GetStatusResponse;
import dev.cloudeko.state.api.v1.StateServiceGrpcClient;
import dev.cloudeko.state.client.StateException;
import io.vertx.core.net.SocketAddress;
import io.vertx.ext.auth.authentication.TokenCredentials;
import io.vertx.grpc.client.GrpcClient;
import io.vertx.grpc.client.GrpcClientOptions;
import io.vertx.grpc.client.GrpcClientRequest;
import io.vertx.grpc.client.GrpcClientResponse;
import io.vertx.grpc.client.InvalidStatusException;
import io.vertx.grpc.common.GrpcStatus;
import io.vertx.grpc.common.ServiceMethod;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;

public abstract class GrpcContractTest extends ContractTest {

  private static final long MAX_MESSAGE_BYTES = 64L * 1024 * 1024;

  protected final List<String> responses = new CopyOnWriteArrayList<>();

  private GrpcClient grpc;

  @BeforeEach
  void createGrpcClient() {
    grpc = GrpcClient.client(vertx, new GrpcClientOptions().setMaxMessageSize(MAX_MESSAGE_BYTES));
  }

  @AfterEach
  void closeGrpcClient() throws TimeoutException {
    grpc.close().await(TIMEOUT);
  }

  protected <Request, Response> Response sendAuthorization(ServiceMethod<Response, Request> method, Request request,
      String authorization) throws TimeoutException {
    SocketAddress address = SocketAddress.domainSocketAddress(options.getSocket());
    GrpcClientRequest<Request, Response> grpcRequest = grpc.request(address, method).await(TIMEOUT);
    if (authorization != null) {
      grpcRequest.headers().set("authorization", authorization);
    }
    GrpcClientResponse<Request, Response> response = grpcRequest.send(request).await(TIMEOUT);
    try {
      Response body = response.last().await(TIMEOUT);
      responses.add(String.valueOf(body));
      return body;
    } catch (InvalidStatusException failure) {
      responses.add(String.valueOf(response.statusMessage()));
      throw new StateException(response.status(), response.statusMessage());
    }
  }

  protected <Request, Response> Response send(ServiceMethod<Response, Request> method, Request request, String token)
      throws TimeoutException {
    return sendAuthorization(method, request, new TokenCredentials(token).toHttpAuthorization());
  }

  protected <Request, Response> Throwable fail(ServiceMethod<Response, Request> method, Request request, String token) {
    String authorization = token == null ? null : new TokenCredentials(token).toHttpAuthorization();
    return failAuthorization(method, request, authorization);
  }

  protected <Request, Response> Throwable failAuthorization(ServiceMethod<Response, Request> method, Request request,
      String authorization) {
    return catchThrowable(() -> sendAuthorization(method, request, authorization));
  }

  protected GetStatusResponse status(String token) throws TimeoutException {
    return send(StateServiceGrpcClient.GetStatus, GetStatusRequest.getDefaultInstance(), token);
  }

  protected void assertFailure(Throwable failure, GrpcStatus status, String text) {
    assertThat(failure).isInstanceOf(StateException.class).message().contains(text).endsWith(".");
    assertThat(((StateException) failure).getStatus()).as(failure.getMessage()).isEqualTo(status);
  }

  protected ConnectRequest.Builder connectRequest() {
    return testBackend().connectRequest(testBackend().password()).setStore(newStoreName());
  }

  protected Connection connect(ConnectRequest.Builder request) throws TimeoutException {
    return sendAuthorization(StateServiceGrpcClient.Connect, request.build(), null);
  }

  protected String connect() throws TimeoutException {
    return connect(connectRequest()).getToken();
  }
}
