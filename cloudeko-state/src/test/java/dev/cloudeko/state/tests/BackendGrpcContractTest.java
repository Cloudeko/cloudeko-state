package dev.cloudeko.state.tests;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.protobuf.util.Durations;
import dev.cloudeko.state.StateService;
import dev.cloudeko.state.StateServiceOptions;
import dev.cloudeko.state.api.v1.ConnectRequest;
import dev.cloudeko.state.api.v1.DisconnectRequest;
import dev.cloudeko.state.api.v1.GetEntryRequest;
import dev.cloudeko.state.api.v1.GetStatusResponse;
import dev.cloudeko.state.api.v1.MemoryDriver;
import dev.cloudeko.state.api.v1.SqlDriver;
import dev.cloudeko.state.api.v1.StateServiceGrpcClient;
import dev.cloudeko.state.client.ConnectOptions;
import dev.cloudeko.state.client.StoreDriver;
import dev.cloudeko.state.tests.contract.GrpcContractTest;
import dev.cloudeko.state.tests.contract.TestBackend;
import io.vertx.grpc.common.GrpcStatus;
import java.util.List;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.Test;

class BackendGrpcContractTest extends GrpcContractTest {

  private final TestDriver driver = new TestDriver();

  @Override
  protected TestBackend testBackend() {
    return new TestBackend() {

      @Override
      public StateService createService(StateServiceOptions options) {
        return StateService.create(options, List.of(driver));
      }

      @Override
      public ConnectRequest.Builder connectRequest(String password) {
        return request("test://db/orders", "anne", password);
      }

      @Override
      public ConnectOptions connectOptions() {
        return new ConnectOptions().setDriver(StoreDriver.SQL).setUrl("test://db/orders").setUsername("anne")
            .setPassword(password());
      }

      @Override
      public String password() {
        return "made-up-secret";
      }
    };
  }

  private ConnectRequest.Builder request(String url, String username, String password) {
    SqlDriver.Builder sql = SqlDriver.newBuilder().setUrl(url).setUsername(username);
    if (password != null) {
      sql.setPassword(password);
    }
    return ConnectRequest.newBuilder().setStore("orders").setSql(sql);
  }

  private GetStatusResponse statusFromProbe() throws TimeoutException {
    String token = connect(request("test://db/probe", "probe", null)).getToken();
    return status(token);
  }

  @Test
  void sharesTheBackendOfOneUrlInAnyForm() throws TimeoutException {
    String token = connect(request("test://db/orders", "anne", "made-up-secret")).getToken();
    connect(request("TEST://DB/orders", "anne", "made-up-secret"));

    GetStatusResponse status = status(token);

    assertThat(driver.getConnectCount()).isEqualTo(1);
    assertThat(status.getBackendCount()).isEqualTo(1);
    assertThat(status.getConnectionCount()).isEqualTo(2);
  }

  @Test
  void opensABackendPerUrlUsernameAndPassword() throws TimeoutException {
    String token = connect(request("test://db/orders", "anne", "made-up-secret")).getToken();
    connect(request("test://db/carts", "anne", "made-up-secret"));
    connect(request("test://db/orders", "bob", "made-up-secret"));
    connect(request("test://db/orders", "anne", "other-secret"));
    connect(request("test://db/orders", "anne", null));

    assertThat(driver.getConnectCount()).isEqualTo(5);
    assertThat(status(token).getBackendCount()).isEqualTo(5);
  }

  @Test
  void refusesADriverThatTheServiceLacks() throws TimeoutException {
    MemoryDriver memory = MemoryDriver.getDefaultInstance();
    ConnectRequest request = ConnectRequest.newBuilder().setStore("orders").setMemory(memory).build();

    Throwable failure = fail(StateServiceGrpcClient.Connect, request, null);

    assertFailure(failure, GrpcStatus.INVALID_ARGUMENT, "The service has no driver 'memory'.");
    assertThat(statusFromProbe().getBackendCount()).isEqualTo(1);
  }

  @Test
  void refusesASpecificationThatTheDriverRefuses() throws TimeoutException {
    Throwable failure = fail(StateServiceGrpcClient.Connect, request("nothing://db", "anne", null).build(), null);

    assertFailure(failure, GrpcStatus.INVALID_ARGUMENT, "Field 'sql.url' has scheme 'nothing', not 'test'.");
    assertThat(driver.getConnectCount()).isZero();
    assertThat(statusFromProbe().getBackendCount()).isEqualTo(1);
  }

  @Test
  void forgetsABackendThatCannotBeReached() throws TimeoutException {
    ConnectRequest request = request(TestDriver.UNREACHABLE_URL, "anne", null).build();

    Throwable failure = fail(StateServiceGrpcClient.Connect, request, null);

    GetStatusResponse status = statusFromProbe();

    assertFailure(failure, GrpcStatus.UNAVAILABLE, "Database 'test://unreachable' cannot be used.");
    assertThat(status.getBackendCount()).isEqualTo(1);
    assertThat(status.getConnectionCount()).isEqualTo(1);
  }

  @Test
  void connectsAfterABackendThatRefusedTheCredentials() throws TimeoutException {
    ConnectRequest refused = request("test://db/orders", "anne", TestDriver.WRONG_PASSWORD).build();
    Throwable failure = fail(StateServiceGrpcClient.Connect, refused, null);

    String token = connect(request("test://db/orders", "anne", "made-up-secret")).getToken();

    String message = "Database 'test://db/orders' refused the credentials of user 'anne'.";
    assertFailure(failure, GrpcStatus.PERMISSION_DENIED, message);
    assertThat(driver.getConnectCount()).isEqualTo(1);
    assertThat(status(token).getBackendCount()).isEqualTo(1);
  }

  @Test
  void refusesATokenAfterTheIdleTimeout() throws TimeoutException {
    ConnectRequest.Builder request = request("test://db/orders", "anne", "made-up-secret");
    String token = connect(request.setIdleTimeout(Durations.fromSeconds(10))).getToken();

    vertx.timer(10_500).await(TIMEOUT);

    Throwable failure = fail(StateServiceGrpcClient.GetEntry, GetEntryRequest.newBuilder().setKey("anne/7").build(), token);
    assertFailure(failure, GrpcStatus.UNAUTHENTICATED, "connect again");
    assertThat(driver.getCloseCount()).isEqualTo(1);
    assertThat(statusFromProbe().getBackendCount()).isEqualTo(1);
  }

  @Test
  void closesEveryBackendWhenTheServiceStops() throws TimeoutException {
    connect(request("test://db/orders", "anne", "made-up-secret"));
    connect(request("test://db/carts", "anne", "made-up-secret"));

    restart();

    assertThat(driver.getCloseCount()).isEqualTo(2);
    assertThat(statusFromProbe().getBackendCount()).isEqualTo(1);
  }

  @Test
  void closesTheBackendWithItsLastConnection() throws TimeoutException {
    String token = connect(request("test://db/orders", "anne", "made-up-secret")).getToken();
    String lastToken = connect(request("test://db/orders", "anne", "made-up-secret")).getToken();

    send(StateServiceGrpcClient.Disconnect, DisconnectRequest.getDefaultInstance(), token);
    int closeCountWithOneConnection = driver.getCloseCount();
    send(StateServiceGrpcClient.Disconnect, DisconnectRequest.getDefaultInstance(), lastToken);

    assertThat(closeCountWithOneConnection).isZero();
    assertThat(driver.getCloseCount()).isEqualTo(1);
    assertThat(statusFromProbe().getBackendCount()).isEqualTo(1);
  }
}
