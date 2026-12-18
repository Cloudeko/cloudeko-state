package dev.cloudeko.state.tests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import dev.cloudeko.state.StateServiceOptions;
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
  void stateServiceOptions() throws IOException {
    assertFixture("StateServiceOptions", StateServiceOptions::new, StateServiceOptions::toJson,
        StateServiceOptions::new);
  }
}
