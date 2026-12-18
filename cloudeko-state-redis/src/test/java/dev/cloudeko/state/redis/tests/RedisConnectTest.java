package dev.cloudeko.state.redis.tests;

import static org.assertj.core.api.Assertions.assertThat;

import dev.cloudeko.state.api.v1.ConnectRequest;
import dev.cloudeko.state.api.v1.RedisDriver;
import dev.cloudeko.state.api.v1.StateServiceGrpcClient;
import dev.cloudeko.state.tests.contract.GrpcContractTest;
import dev.cloudeko.state.tests.contract.TestBackend;
import io.vertx.grpc.common.GrpcStatus;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@EnabledIf("dev.cloudeko.state.redis.tests.RedisTestBackend#isDockerAvailable")
class RedisConnectTest extends GrpcContractTest {

  @BeforeAll
  static void startRedis() {
    RedisTestBackend.CONTAINER_WITH_PASSWORD.start();
  }

  @AfterAll
  static void stopRedis() {
    RedisTestBackend.CONTAINER_WITH_PASSWORD.stop();
  }

  @Override
  protected TestBackend testBackend() {
    return new RedisTestBackend(RedisTestBackend.CONTAINER_WITH_PASSWORD, RedisTestBackend.PASSWORD);
  }

  private final RedisTestBackend backend = new RedisTestBackend(RedisTestBackend.CONTAINER_WITH_PASSWORD, null);

  private ConnectRequest request(String url, String password) {
    RedisDriver redis = RedisDriver.newBuilder().setUrl(url).setPassword(password).build();
    return ConnectRequest.newBuilder().setStore("orders").setRedis(redis).build();
  }

  @Test
  void refusesAWrongPassword() {
    ConnectRequest request = request(backend.url(), "made-up-wrong-password");

    Throwable failure = fail(StateServiceGrpcClient.Connect, request, null);

    assertFailure(failure, GrpcStatus.PERMISSION_DENIED, "refused the credentials of user 'default'.");
    assertThat(failure.getMessage()).doesNotContain("made-up-wrong-password");
  }

  @Test
  void refusesAConnectionWithoutPassword() {
    Throwable failure = fail(StateServiceGrpcClient.Connect, request(backend.url(), ""), null);

    assertFailure(failure, GrpcStatus.PERMISSION_DENIED, "refused the credentials of user 'default'.");
  }

  @Test
  void failsWhenRedisCannotBeReached() {
    ConnectRequest request = request("redis://127.0.0.1:1/0", RedisTestBackend.PASSWORD);

    Throwable failure = fail(StateServiceGrpcClient.Connect, request, null);

    assertFailure(failure, GrpcStatus.UNAVAILABLE, "Redis server 'redis://127.0.0.1:1/0' cannot be used.");
    assertThat(failure.getMessage()).doesNotContain(RedisTestBackend.PASSWORD);
  }

  @ParameterizedTest
  @ValueSource(strings = { "redis://:made-up-secret@127.0.0.1/0", "redis://anne:made-up-secret@127.0.0.1/0" })
  void refusesAUrlWithAPassword(String url) {
    Throwable failure = fail(StateServiceGrpcClient.Connect, request(url, ""), null);

    assertFailure(failure, GrpcStatus.INVALID_ARGUMENT, "'redis.url'");
    assertThat(failure.getMessage()).doesNotContain("made-up-secret");
  }

  @Test
  void refusesAUrlOfAnotherScheme() {
    Throwable failure = fail(StateServiceGrpcClient.Connect, request("http://127.0.0.1/0", ""), null);

    assertFailure(failure, GrpcStatus.INVALID_ARGUMENT, "'redis.url'");
  }

  @Test
  void sharesTheBackendOfOneUrlInAnyForm() throws TimeoutException {
    ConnectRequest request = request(backend.otherFormOfUrl(), RedisTestBackend.PASSWORD);

    String token = connect();
    sendAuthorization(StateServiceGrpcClient.Connect, request, null);

    assertThat(status(token).getBackendCount()).isEqualTo(1);
  }
}
