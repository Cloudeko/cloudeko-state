package dev.cloudeko.state.connection;

import dev.cloudeko.state.api.v1.SetEntryRequest;
import io.vertx.grpc.common.GrpcStatus;
import io.vertx.grpc.server.StatusException;
import java.time.Duration;

/**
 * How long an entry lives: longer than 0 and at most 365 days, or {@code null} when the entry does not expire.
 *
 * @param duration the time, or {@code null}
 */
public record TimeToLive(Duration duration) {

  private static final Duration MAX_TTL = Duration.ofDays(365);

  /**
   * Reads the ttl of a request.
   *
   * @param request the request
   * @throws StatusException with {@code INVALID_ARGUMENT} when the ttl is not a duration, or is out of range
   */
  public TimeToLive(SetEntryRequest request) {
    this(request.hasTtl() ? new ProtoDuration("ttl", request.getTtl()).duration() : null);
  }

  /**
   * @throws StatusException with {@code INVALID_ARGUMENT} when the ttl is out of range
   */
  public TimeToLive {
    if (duration != null && (duration.isNegative() || duration.isZero() || duration.compareTo(MAX_TTL) > 0)) {
      String message = "Field 'ttl' must be longer than 0s and at most 31536000s, not " + new ProtoDuration(duration) + ".";
      throw new StatusException(GrpcStatus.INVALID_ARGUMENT, message);
    }
  }
}
