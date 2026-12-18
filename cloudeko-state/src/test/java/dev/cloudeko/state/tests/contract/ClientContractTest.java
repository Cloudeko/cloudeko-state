package dev.cloudeko.state.tests.contract;

import dev.cloudeko.state.client.StateClient;
import dev.cloudeko.state.client.StateClientOptions;
import dev.cloudeko.state.client.StateStore;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;

public abstract class ClientContractTest extends ContractTest {

  protected StateClient client;

  @BeforeEach
  void createClient() {
    client = StateClient.create(vertx, new StateClientOptions().setSocket(options.getSocket()));
  }

  @AfterEach
  void closeClient() throws TimeoutException {
    client.close().await(TIMEOUT);
  }

  protected StateStore connect() throws TimeoutException {
    return client.connect(newStoreName(), testBackend().connectOptions()).await(TIMEOUT);
  }
}
