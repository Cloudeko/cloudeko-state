package dev.cloudeko.state.sql.tests;

import static org.assertj.core.api.Assertions.assertThat;

import dev.cloudeko.state.api.v1.ConnectRequest;
import dev.cloudeko.state.api.v1.Connection;
import dev.cloudeko.state.api.v1.SqlDriver;
import dev.cloudeko.state.api.v1.StateServiceGrpcClient;
import dev.cloudeko.state.tests.contract.GrpcContractTest;
import dev.cloudeko.state.tests.contract.TestBackend;
import io.vertx.grpc.common.GrpcStatus;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeoutException;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SqliteConnectTest extends GrpcContractTest {

  @Override
  protected TestBackend testBackend() {
    return new SqliteTestBackend();
  }

  private ConnectRequest request(String url) {
    return ConnectRequest.newBuilder().setStore(newStoreName()).setSql(SqlDriver.newBuilder().setUrl(url)).build();
  }

  @Test
  void createsTheFileInTheDataFolder() throws TimeoutException, IOException {
    connect();

    try (Stream<Path> files = Files.list(Path.of(options.getDataDirectory()))) {
      List<String> names = files.map(file -> file.getFileName().toString()).toList();
      assertThat(names).allMatch(name -> name.startsWith("state.db")).contains("state.db");
    }
  }

  @Test
  void sharesTheBackendOfOneFile() throws TimeoutException {
    Connection connection = sendAuthorization(StateServiceGrpcClient.Connect, request("sqlite:state.db"), null);
    sendAuthorization(StateServiceGrpcClient.Connect, request("sqlite:./sub/../state.db"), null);

    assertThat(status(connection.getToken()).getBackendCount()).isEqualTo(1);
  }

  @ParameterizedTest
  @ValueSource(strings = { "sqlite:../state.db", "sqlite:/etc/state.db", "sqlite:", "sqlite:." })
  void refusesAFileOutsideTheDataFolder(String url) {
    Throwable failure = fail(StateServiceGrpcClient.Connect, request(url), null);

    assertFailure(failure, GrpcStatus.INVALID_ARGUMENT, "'sql.url'");
  }

  @Test
  void refusesCredentials() {
    SqlDriver.Builder sql = SqlDriver.newBuilder().setUrl("sqlite:state.db").setUsername("anne");
    sql.setPassword("made-up-secret");
    ConnectRequest request = ConnectRequest.newBuilder().setStore("orders").setSql(sql).build();

    Throwable failure = fail(StateServiceGrpcClient.Connect, request, null);

    assertFailure(failure, GrpcStatus.INVALID_ARGUMENT, "'sql.username'");
  }

  @ParameterizedTest
  @ValueSource(strings = { "oracle://db/orders", "postgres://db/orders", "jdbc:sqlite:state.db", "state.db" })
  void refusesAUrlOfAnUnknownScheme(String url) {
    Throwable failure = fail(StateServiceGrpcClient.Connect, request(url), null);

    assertFailure(failure, GrpcStatus.INVALID_ARGUMENT, "'sql.url'");
    assertThat(failure.getMessage()).contains("'postgresql', 'mariadb', 'sqlserver', 'sqlite'.");
  }

  @Test
  void takesASchemeInUpperCase() throws TimeoutException {
    Connection connection = sendAuthorization(StateServiceGrpcClient.Connect, request("SQLITE:state.db"), null);

    assertThat(connection.getToken()).isNotEmpty();
  }

  @Test
  void refusesARequestWithoutUrl() {
    Throwable failure = fail(StateServiceGrpcClient.Connect, request(""), null);

    assertFailure(failure, GrpcStatus.INVALID_ARGUMENT, "'sql.url'");
  }

  @Test
  void failsWhenTheFolderOfTheFileIsMissing() {
    Throwable failure = fail(StateServiceGrpcClient.Connect, request("sqlite:missing/state.db"), null);

    assertFailure(failure, GrpcStatus.UNAVAILABLE, "cannot be used.");
  }
}
