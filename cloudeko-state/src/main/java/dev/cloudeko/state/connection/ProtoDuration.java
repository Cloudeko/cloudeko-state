package dev.cloudeko.state.connection;

import com.google.protobuf.util.Durations;
import io.vertx.grpc.common.GrpcStatus;
import io.vertx.grpc.server.StatusException;
import java.time.Duration;

/**
 * A {@code google.protobuf.Duration} of a request, as a {@link Duration}.
 *
 * @param duration the duration
 */
record ProtoDuration(Duration duration) {

  /**
   * Reads a duration of a request.
   *
   * @param field the field, which the message names
   * @param duration the duration
   * @throws StatusException with {@code INVALID_ARGUMENT} when the seconds and the nanos have different signs, or the
   * nanos are out of range
   */
  ProtoDuration(String field, com.google.protobuf.Duration duration) {
    if (!Durations.isValid(duration)) {
      throw new StatusException(GrpcStatus.INVALID_ARGUMENT, "Field '" + field + "' is not a duration.");
    }
    this(Duration.ofSeconds(duration.getSeconds(), duration.getNanos()));
  }

  /**
   * @return the duration as a message shows it, such as {@code 10s}
   */
  @Override
  public String toString() {
    return Durations.toString(Durations.fromNanos(duration.toNanos()));
  }
}
