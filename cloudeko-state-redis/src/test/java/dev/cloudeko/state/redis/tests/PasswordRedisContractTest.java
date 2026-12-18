package dev.cloudeko.state.redis.tests;

import dev.cloudeko.state.tests.contract.ContractSuite;
import dev.cloudeko.state.tests.contract.TestBackend;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.condition.EnabledIf;

@EnabledIf("dev.cloudeko.state.redis.tests.RedisTestBackend#isDockerAvailable")
class PasswordRedisContractTest extends ContractSuite {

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
}
