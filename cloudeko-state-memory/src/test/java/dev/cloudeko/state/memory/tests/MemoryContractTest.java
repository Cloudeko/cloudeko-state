package dev.cloudeko.state.memory.tests;

import dev.cloudeko.state.StateService;
import dev.cloudeko.state.StateServiceOptions;
import dev.cloudeko.state.api.v1.ConnectRequest;
import dev.cloudeko.state.api.v1.MemoryDriver;
import dev.cloudeko.state.client.ConnectOptions;
import dev.cloudeko.state.client.StoreDriver;
import dev.cloudeko.state.tests.contract.ContractSuite;
import dev.cloudeko.state.tests.contract.TestBackend;
import java.util.List;

class MemoryContractTest extends ContractSuite {

  @Override
  protected TestBackend testBackend() {
    return new TestBackend() {

      @Override
      public StateService createService(StateServiceOptions options) {
        return StateService.create(options, List.of(new dev.cloudeko.state.memory.MemoryDriver()));
      }

      @Override
      public ConnectRequest.Builder connectRequest(String password) {
        return ConnectRequest.newBuilder().setMemory(MemoryDriver.getDefaultInstance());
      }

      @Override
      public ConnectOptions connectOptions() {
        return new ConnectOptions().setDriver(StoreDriver.MEMORY);
      }

      @Override
      public String password() {
        return null;
      }
    };
  }
}
