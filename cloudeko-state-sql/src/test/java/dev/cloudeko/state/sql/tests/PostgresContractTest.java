package dev.cloudeko.state.sql.tests;

import dev.cloudeko.state.tests.contract.ContractSuite;
import dev.cloudeko.state.tests.contract.TestBackend;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.condition.EnabledIf;

@EnabledIf("dev.cloudeko.state.sql.tests.PostgresTestBackend#isDockerAvailable")
class PostgresContractTest extends ContractSuite {

  @BeforeAll
  static void startDatabase() {
    PostgresTestBackend.CONTAINER.start();
  }

  @AfterAll
  static void stopDatabase() {
    PostgresTestBackend.CONTAINER.stop();
  }

  @Override
  protected TestBackend testBackend() {
    return new PostgresTestBackend();
  }
}
