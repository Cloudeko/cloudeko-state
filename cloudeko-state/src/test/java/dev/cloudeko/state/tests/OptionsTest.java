package dev.cloudeko.state.tests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import dev.cloudeko.state.StateServiceOptions;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class OptionsTest {

  @Test
  void stateServiceOptions() throws IOException {
    JsonObject fixture;
    try (InputStream resource = OptionsTest.class.getResourceAsStream("/options/StateServiceOptions.json")) {
      fixture = new JsonObject(new String(resource.readAllBytes(), StandardCharsets.UTF_8));
    }
    for (Object valid : fixture.getJsonArray("valid", new JsonArray())) {
      StateServiceOptions options = new StateServiceOptions((JsonObject) valid);
      assertThat(options.toJson()).isEqualTo(valid);
      assertThat(new StateServiceOptions(options).toJson()).isEqualTo(valid);
    }
    JsonObject empty = new StateServiceOptions(new JsonObject()).toJson();
    for (Object unset : fixture.getJsonArray("unset", new JsonArray())) {
      assertThat(empty.containsKey((String) unset)).as((String) unset).isFalse();
    }
    for (Object invalid : fixture.getJsonArray("invalid", new JsonArray())) {
      JsonObject entry = (JsonObject) invalid;
      Throwable failure = catchThrowable(() -> new StateServiceOptions(entry.getJsonObject("given")));
      assertThat(failure).isInstanceOf(IllegalArgumentException.class).hasMessage(entry.getString("error"));
    }
  }
}
