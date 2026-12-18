package dev.cloudeko.state.redis.tests;

import dev.cloudeko.state.StateService;
import dev.cloudeko.state.StateServiceOptions;
import dev.cloudeko.state.api.v1.ConnectRequest;
import dev.cloudeko.state.api.v1.RedisDriver;
import dev.cloudeko.state.client.ConnectOptions;
import dev.cloudeko.state.client.StoreDriver;
import dev.cloudeko.state.tests.contract.TestBackend;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.GenericContainer;

final class RedisTestBackend implements TestBackend {

  static final int PORT = 6379;
  static final String IMAGE = System.getProperty("cloudeko.state.test.redis.image", "redis:7-alpine");
  static final String PASSWORD = "made-up-" + UUID.randomUUID();
  static final GenericContainer<?> CONTAINER_WITHOUT_PASSWORD = new GenericContainer<>(IMAGE).withExposedPorts(PORT);
  static final GenericContainer<?> CONTAINER_WITH_PASSWORD = new GenericContainer<>(IMAGE).withExposedPorts(PORT)
      .withCommand("redis-server", "--requirepass", PASSWORD);

  private final GenericContainer<?> container;
  private final String password;

  RedisTestBackend(GenericContainer<?> container, String password) {
    this.container = container;
    this.password = password;
  }

  static boolean isDockerAvailable() {
    return DockerClientFactory.instance().isDockerAvailable();
  }

  String url() {
    return "redis://" + container.getHost() + ":" + container.getMappedPort(PORT) + "/0";
  }

  String otherFormOfUrl() {
    String host = container.getHost().toUpperCase(Locale.ROOT);
    return "REDIS://" + host + ":" + container.getMappedPort(PORT) + "/0";
  }

  @Override
  public StateService createService(StateServiceOptions options) {
    return StateService.create(options, List.of(new dev.cloudeko.state.redis.RedisDriver()));
  }

  @Override
  public ConnectRequest.Builder connectRequest(String password) {
    RedisDriver.Builder redis = RedisDriver.newBuilder().setUrl(url());
    if (password != null) {
      redis.setPassword(password);
    }
    return ConnectRequest.newBuilder().setRedis(redis);
  }

  @Override
  public ConnectOptions connectOptions() {
    ConnectOptions options = new ConnectOptions().setDriver(StoreDriver.REDIS).setUrl(url());
    return password == null ? options : options.setPassword(password);
  }

  @Override
  public String password() {
    return password;
  }
}
