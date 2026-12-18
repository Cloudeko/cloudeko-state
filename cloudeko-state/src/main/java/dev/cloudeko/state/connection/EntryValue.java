package dev.cloudeko.state.connection;

import com.google.protobuf.InvalidProtocolBufferException;
import com.google.protobuf.Value;
import com.google.protobuf.util.JsonFormat;
import io.vertx.core.buffer.Buffer;
import io.vertx.grpc.common.GrpcStatus;
import io.vertx.grpc.server.StatusException;
import java.nio.charset.StandardCharsets;

/**
 * The value of an entry as JSON text, which is how a store keeps it: at most 1 MiB.
 *
 * @param json the JSON text
 */
public record EntryValue(Buffer json) {

  /**
   * The most bytes of a value, as JSON text.
   */
  public static final int MAX_LENGTH = 1024 * 1024;

  /**
   * Reads the value of a request.
   *
   * @param value the value, or {@code null} when the request has none
   * @throws StatusException with {@code INVALID_ARGUMENT} when the value is missing, has no JSON text, such as a
   * number that is not finite, or has more than 1 MiB as JSON text
   */
  public EntryValue(Value value) {
    if (value == null) {
      throw new StatusException(GrpcStatus.INVALID_ARGUMENT, "Field 'value' is missing.");
    }
    String text;
    try {
      text = JsonFormat.printer().omittingInsignificantWhitespace().print(value);
    } catch (InvalidProtocolBufferException | IllegalArgumentException failure) {
      throw new StatusException(GrpcStatus.INVALID_ARGUMENT, "Field 'value' is not a JSON value.");
    }
    byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
    if (bytes.length > MAX_LENGTH) {
      String message = "Field 'value' must be at most 1048576 bytes as JSON, not " + bytes.length + " bytes.";
      throw new StatusException(GrpcStatus.INVALID_ARGUMENT, message);
    }
    this(Buffer.buffer(bytes));
  }
}
