package dev.cloudeko.state.api.tests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import dev.cloudeko.state.client.ConnectOptions;
import dev.cloudeko.state.client.StateClient;
import dev.cloudeko.state.client.StateClientOptions;
import dev.cloudeko.state.client.StoreDriver;
import io.vertx.core.Vertx;
import io.vertx.core.json.JsonObject;
import org.junit.jupiter.api.Test;

class ConnectOptionsTest {

  private static final String PASSWORD = "made-up-secret";

  private static final String URL = "postgresql://db/orders";

  private final ConnectOptions options = new ConnectOptions().setDriver(StoreDriver.SQL).setUrl(URL)
      .setUsername("anne")
      .setPassword(PASSWORD);

  @Test
  void neverWritesThePasswordToJson() {
    assertThat(options.toJson().encode()).doesNotContain(PASSWORD);
  }

  @Test
  void neverShowsThePassword() {
    assertThat(options.toString()).contains("anne").doesNotContain(PASSWORD);
  }

  @Test
  void neverReadsAPasswordFromJson() {
    assertThat(new ConnectOptions(new JsonObject().put("password", PASSWORD)).getPassword()).isNull();
  }

  @Test
  void copiesThePassword() {
    assertThat(new ConnectOptions(options).getPassword()).isEqualTo(PASSWORD);
  }

  @Test
  void keepsACopyThatDoesNotChangeWithTheOriginal() {
    ConnectOptions copy = new ConnectOptions(options);

    options.setUrl("postgresql://other/orders");

    assertThat(copy.getUrl()).isEqualTo("postgresql://db/orders");
  }

  @Test
  void refusesAClientWithoutSocket() {
    Vertx vertx = Vertx.vertx();
    try {
      Throwable failure = catchThrowable(() -> StateClient.create(vertx, new StateClientOptions()));

      assertThat(failure).isInstanceOf(IllegalArgumentException.class).hasMessage("Field 'socket' is missing.");
    } finally {
      vertx.close();
    }
  }
}
