package dev.cloudeko.state.sql.tests;

import dev.cloudeko.state.StateService;
import dev.cloudeko.state.StateServiceOptions;
import dev.cloudeko.state.api.v1.ConnectRequest;
import dev.cloudeko.state.api.v1.SqlDriver;
import dev.cloudeko.state.client.ConnectOptions;
import dev.cloudeko.state.client.StoreDriver;
import dev.cloudeko.state.tests.contract.TestBackend;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.postgresql.PostgreSQLContainer;

final class PostgresTestBackend implements TestBackend {

  static final String PASSWORD = "Made-up-" + UUID.randomUUID();
  static final int PORT = 5432;
  private static final String IMAGE = System.getProperty("cloudeko.state.test.postgres.image", "postgres:17-alpine");
  static final PostgreSQLContainer CONTAINER = new PostgreSQLContainer(IMAGE).withPassword(PASSWORD);

  static boolean isDockerAvailable() {
    return DockerClientFactory.instance().isDockerAvailable();
  }

  String url() {
    return "postgresql://" + CONTAINER.getHost() + ":" + CONTAINER.getMappedPort(PORT) + "/" + CONTAINER.getDatabaseName();
  }

  String otherFormOfUrl() {
    String host = CONTAINER.getHost().toUpperCase(Locale.ROOT);
    return "POSTGRESQL://" + host + ":" + CONTAINER.getMappedPort(PORT) + "/" + CONTAINER.getDatabaseName();
  }

  @Override
  public StateService createService(StateServiceOptions options) {
    return StateService.create(options, List.of(new dev.cloudeko.state.sql.SqlDriver()));
  }

  @Override
  public ConnectRequest.Builder connectRequest(String password) {
    SqlDriver.Builder sql = SqlDriver.newBuilder().setUrl(url()).setUsername(CONTAINER.getUsername());
    return ConnectRequest.newBuilder().setSql(sql.setPassword(password));
  }

  @Override
  public ConnectOptions connectOptions() {
    return new ConnectOptions().setDriver(StoreDriver.SQL).setUrl(url()).setUsername(CONTAINER.getUsername())
        .setPassword(PASSWORD);
  }

  @Override
  public String password() {
    return PASSWORD;
  }
}
