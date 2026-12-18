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
import org.testcontainers.mariadb.MariaDBContainer;

final class MariaDbTestBackend implements TestBackend {

  static final String PASSWORD = "Made-up-" + UUID.randomUUID();
  static final int PORT = 3306;
  private static final String IMAGE = System.getProperty("cloudeko.state.test.mariadb.image", "mariadb:11.8");
  static final MariaDBContainer CONTAINER = new MariaDBContainer(IMAGE).withPassword(PASSWORD);

  static boolean isDockerAvailable() {
    return DockerClientFactory.instance().isDockerAvailable();
  }

  String url() {
    return "mariadb://" + CONTAINER.getHost() + ":" + CONTAINER.getMappedPort(PORT) + "/" + CONTAINER.getDatabaseName();
  }

  String otherFormOfUrl() {
    String host = CONTAINER.getHost().toUpperCase(Locale.ROOT);
    return "MARIADB://" + host + ":" + CONTAINER.getMappedPort(PORT) + "/" + CONTAINER.getDatabaseName();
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
