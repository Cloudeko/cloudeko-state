package dev.cloudeko.state.client.impl;

import com.google.protobuf.InvalidProtocolBufferException;
import com.google.protobuf.Value;
import com.google.protobuf.util.JsonFormat;
import io.vertx.core.json.DecodeException;
import io.vertx.core.json.EncodeException;
import io.vertx.core.json.Json;

/**
 * The value of an entry, as the {@code google.protobuf.Value} of the protocol. It converts from and to JSON as Vert.x
 * has it, a {@code JsonObject}, a {@code JsonArray}, a {@code String}, a {@code Number}, a {@code Boolean} or
 * {@code null}, through the JSON text of the value. Making one from a Java value that is not JSON throws an
 * {@link IllegalArgumentException}.
 */
final class EntryValue {

  private final Value value;

  EntryValue(Value value) {
    this.value = value;
  }

  EntryValue(Object json) {
    try {
      Value.Builder builder = Value.newBuilder();
      JsonFormat.parser().merge(Json.encode(json), builder);
      this.value = builder.build();
    } catch (EncodeException | InvalidProtocolBufferException failure) {
      String message = "A value of type '" + json.getClass().getName() + "' is not a JSON value.";
      throw new IllegalArgumentException(message, failure);
    }
  }

  /**
   * @return the value of the protocol
   */
  Value toProtobuf() {
    return value;
  }

  /**
   * @return the value as Vert.x has JSON
   * @throws IllegalStateException when the value has no JSON text, such as a number that is not finite
   */
  Object toJson() {
    try {
      return Json.decodeValue(JsonFormat.printer().omittingInsignificantWhitespace().print(value));
    } catch (DecodeException | InvalidProtocolBufferException failure) {
      throw new IllegalStateException("The service returned a value that is not JSON.", failure);
    }
  }
}
