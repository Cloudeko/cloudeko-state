package dev.cloudeko.state.sql.tests;

import dev.cloudeko.state.tests.contract.ContractSuite;
import dev.cloudeko.state.tests.contract.TestBackend;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.condition.EnabledIf;

@EnabledIf("dev.cloudeko.state.sql.tests.SqlServerTestBackend#isDockerAvailable")
class SqlServerContractTest extends ContractSuite {

  @BeforeAll
  static void startDatabase() {
    SqlServerTestBackend.CONTAINER.start();
  }

  @AfterAll
  static void stopDatabase() {
    SqlServerTestBackend.CONTAINER.stop();
  }

  @Override
  protected TestBackend testBackend() {
    return new SqlServerTestBackend();
  }
}
