package dev.cloudeko.state.sql.tests;

import dev.cloudeko.state.tests.contract.ContractSuite;
import dev.cloudeko.state.tests.contract.TestBackend;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.condition.EnabledIf;

@EnabledIf("dev.cloudeko.state.sql.tests.MariaDbTestBackend#isDockerAvailable")
class MariaDbContractTest extends ContractSuite {

  @BeforeAll
  static void startDatabase() {
    MariaDbTestBackend.CONTAINER.start();
  }

  @AfterAll
  static void stopDatabase() {
    MariaDbTestBackend.CONTAINER.stop();
  }

  @Override
  protected TestBackend testBackend() {
    return new MariaDbTestBackend();
  }
}
