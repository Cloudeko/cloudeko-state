package dev.cloudeko.state.sql.tests;

import dev.cloudeko.state.tests.contract.ContractSuite;
import dev.cloudeko.state.tests.contract.TestBackend;

class SqliteContractTest extends ContractSuite {

  @Override
  protected TestBackend testBackend() {
    return new SqliteTestBackend();
  }
}
