package dev.cloudeko.state.api.tests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import dev.cloudeko.state.client.ConnectOptions;
import dev.cloudeko.state.client.DeleteOptions;
import dev.cloudeko.state.client.SetOptions;
import dev.cloudeko.state.client.StateClientOptions;
import dev.cloudeko.state.client.StateEntry;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

class OptionsTest {

  private JsonObject fixture(String name) throws IOException {
    try (InputStream resource = OptionsTest.class.getResourceAsStream("/options/" + name + ".json")) {
      return new JsonObject(new String(resource.readAllBytes(), StandardCharsets.UTF_8));
    }
  }

  private <Options> void assertFixture(String name, Function<JsonObject, Options> fromJson,
      Function<Options, JsonObject> toJson,
      Function<Options, Options> copy) throws IOException {
    JsonObject fixture = fixture(name);
    for (Object valid : fixture.getJsonArray("valid", new JsonArray())) {
      Options options = fromJson.apply((JsonObject) valid);
      assertThat(toJson.apply(options)).isEqualTo(valid);
      assertThat(toJson.apply(copy.apply(options))).isEqualTo(valid);
    }
    JsonObject empty = toJson.apply(fromJson.apply(new JsonObject()));
    for (Object unset : fixture.getJsonArray("unset", new JsonArray())) {
      assertThat(empty.containsKey((String) unset)).as((String) unset).isFalse();
    }
    for (Object invalid : fixture.getJsonArray("invalid", new JsonArray())) {
      JsonObject entry = (JsonObject) invalid;
      Throwable failure = catchThrowable(() -> fromJson.apply(entry.getJsonObject("given")));
      assertThat(failure).isInstanceOf(IllegalArgumentException.class).hasMessage(entry.getString("error"));
    }
  }

  @Test
  void stateClientOptions() throws IOException {
    assertFixture("StateClientOptions", StateClientOptions::new, StateClientOptions::toJson, StateClientOptions::new);
  }

  @Test
  void connectOptions() throws IOException {
    assertFixture("ConnectOptions", ConnectOptions::new, ConnectOptions::toJson, ConnectOptions::new);
  }

  @Test
  void setOptions() throws IOException {
    assertFixture("SetOptions", SetOptions::new, SetOptions::toJson, SetOptions::new);
  }

  @Test
  void deleteOptions() throws IOException {
    assertFixture("DeleteOptions", DeleteOptions::new, DeleteOptions::toJson, DeleteOptions::new);
  }

  @Test
  void stateEntry() throws IOException {
    assertFixture("StateEntry", StateEntry::new, StateEntry::toJson, StateEntry::new);
  }
}
