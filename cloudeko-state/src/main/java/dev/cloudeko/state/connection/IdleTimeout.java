package dev.cloudeko.state.connection;

import dev.cloudeko.state.api.v1.ConnectRequest;
import io.vertx.grpc.common.GrpcStatus;
import io.vertx.grpc.server.StatusException;
import java.time.Duration;

/**
 * How long a connection lives without a call: 10 s to 24 h, and 15 minutes when the request has none.
 *
 * @param duration the time
 */
public record IdleTimeout(Duration duration) {

  private static final Duration DEFAULT_TIMEOUT = Duration.ofMinutes(15);
  private static final Duration MIN_TIMEOUT = Duration.ofSeconds(10);
  private static final Duration MAX_TIMEOUT = Duration.ofHours(24);

  /**
   * Reads the idle timeout of a request.
   *
   * @param request the request
   * @throws StatusException with {@code INVALID_ARGUMENT} when the timeout is not a duration, or is out of range
   */
  public IdleTimeout(ConnectRequest request) {
    Duration duration = DEFAULT_TIMEOUT;
    if (request.hasIdleTimeout()) {
      duration = new ProtoDuration("idle_timeout", request.getIdleTimeout()).duration();
    }
    this(duration);
  }

  /**
   * @throws StatusException with {@code INVALID_ARGUMENT} when the timeout is out of range
   */
  public IdleTimeout {
    if (duration.compareTo(MIN_TIMEOUT) < 0 || duration.compareTo(MAX_TIMEOUT) > 0) {
      String message = "Field 'idle_timeout' must be 10s to 86400s, not " + new ProtoDuration(duration) + ".";
      throw new StatusException(GrpcStatus.INVALID_ARGUMENT, message);
    }
  }
}
