package dev.cloudeko.state.sql.tests;

import static org.assertj.core.api.Assertions.assertThat;

import dev.cloudeko.state.api.v1.ConnectRequest;
import dev.cloudeko.state.api.v1.SqlDriver;
import dev.cloudeko.state.api.v1.StateServiceGrpcClient;
import dev.cloudeko.state.tests.contract.GrpcContractTest;
import dev.cloudeko.state.tests.contract.TestBackend;
import io.vertx.grpc.common.GrpcStatus;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;

@EnabledIf("dev.cloudeko.state.sql.tests.MariaDbTestBackend#isDockerAvailable")
class MariaDbConnectTest extends GrpcContractTest {

  @BeforeAll
  static void startDatabase() {
    MariaDbTestBackend.CONTAINER.start();
  }

  @AfterAll
  static void stopDatabase() {
    MariaDbTestBackend.CONTAINER.stop();
  }

  private final MariaDbTestBackend backend = new MariaDbTestBackend();

  @Override
  protected TestBackend testBackend() {
    return backend;
  }

  private ConnectRequest request(String url, String username, String password) {
    SqlDriver sql = SqlDriver.newBuilder().setUrl(url).setUsername(username).setPassword(password).build();
    return ConnectRequest.newBuilder().setStore("orders").setSql(sql).build();
  }

  @Test
  void refusesAWrongPassword() {
    String username = MariaDbTestBackend.CONTAINER.getUsername();
    ConnectRequest request = request(backend.url(), username, "made-up-wrong-password");

    Throwable failure = fail(StateServiceGrpcClient.Connect, request, null);

    assertFailure(failure, GrpcStatus.PERMISSION_DENIED, "refused the credentials of user '" + username + "'.");
    assertThat(failure.getMessage()).doesNotContain("made-up-wrong-password");
  }

  @Test
  void failsWhenTheDatabaseCannotBeReached() {
    ConnectRequest request = request("mariadb://127.0.0.1:1/orders", "anne", MariaDbTestBackend.PASSWORD);

    Throwable failure = fail(StateServiceGrpcClient.Connect, request, null);

    assertFailure(failure, GrpcStatus.UNAVAILABLE, "Database 'mariadb://127.0.0.1:1/orders' cannot be used.");
    assertThat(failure.getMessage()).doesNotContain(MariaDbTestBackend.PASSWORD);
  }

  @Test
  void refusesAUrlWithAPassword() {
    ConnectRequest request = request("mariadb://anne:made-up-secret@127.0.0.1/orders", "", "");

    Throwable failure = fail(StateServiceGrpcClient.Connect, request, null);

    assertFailure(failure, GrpcStatus.INVALID_ARGUMENT, "'sql.url'");
    assertThat(failure.getMessage()).doesNotContain("made-up-secret");
  }

  @Test
  void refusesARequestWithoutUsername() {
    ConnectRequest request = request(backend.url(), "", "");

    Throwable failure = fail(StateServiceGrpcClient.Connect, request, null);

    assertFailure(failure, GrpcStatus.INVALID_ARGUMENT, "'sql.username'");
  }

  @Test
  void sharesTheBackendOfOneUrlInAnyForm() throws TimeoutException {
    String username = MariaDbTestBackend.CONTAINER.getUsername();
    ConnectRequest request = request(backend.otherFormOfUrl(), username, MariaDbTestBackend.PASSWORD);

    String token = connect();
    sendAuthorization(StateServiceGrpcClient.Connect, request, null);

    assertThat(status(token).getBackendCount()).isEqualTo(1);
  }

  @Test
  void appliesTheMigrationsOnce() throws TimeoutException {
    connect();

    restart();

    assertThat(connect()).isNotEmpty();
  }
}
