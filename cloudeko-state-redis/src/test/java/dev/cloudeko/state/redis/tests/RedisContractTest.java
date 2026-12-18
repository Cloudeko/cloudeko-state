package dev.cloudeko.state.redis.tests;

import dev.cloudeko.state.tests.contract.ContractSuite;
import dev.cloudeko.state.tests.contract.TestBackend;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.condition.EnabledIf;

@EnabledIf("dev.cloudeko.state.redis.tests.RedisTestBackend#isDockerAvailable")
class RedisContractTest extends ContractSuite {

  @BeforeAll
  static void startRedis() {
    RedisTestBackend.CONTAINER_WITHOUT_PASSWORD.start();
  }

  @AfterAll
  static void stopRedis() {
    RedisTestBackend.CONTAINER_WITHOUT_PASSWORD.stop();
  }

  @Override
  protected TestBackend testBackend() {
    return new RedisTestBackend(RedisTestBackend.CONTAINER_WITHOUT_PASSWORD, null);
  }
}
