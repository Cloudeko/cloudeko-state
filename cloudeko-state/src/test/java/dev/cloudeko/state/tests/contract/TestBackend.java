package dev.cloudeko.state.tests.contract;

import dev.cloudeko.state.StateService;
import dev.cloudeko.state.StateServiceOptions;
import dev.cloudeko.state.api.v1.ConnectRequest;
import dev.cloudeko.state.client.ConnectOptions;

public interface TestBackend {

  StateService createService(StateServiceOptions options);

  ConnectRequest.Builder connectRequest(String password);

  ConnectOptions connectOptions();

  String password();
}
