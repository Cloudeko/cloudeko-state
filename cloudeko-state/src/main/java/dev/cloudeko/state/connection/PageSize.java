package dev.cloudeko.state.connection;

import io.vertx.grpc.common.GrpcStatus;
import io.vertx.grpc.server.StatusException;

/**
 * The most entries of a page: 1 to 1000, and 100 when the request asks for 0.
 *
 * @param size the size, 1 to 1000
 */
public record PageSize(int size) {

  private static final int DEFAULT_SIZE = 100;
  private static final int MAX_SIZE = 1000;

  /**
   * @throws StatusException with {@code INVALID_ARGUMENT} when the size is negative or over 1000
   */
  public PageSize {
    if (size < 0 || size > MAX_SIZE) {
      String message = "Field 'page_size' must be 0 to 1000, not " + size + ".";
      throw new StatusException(GrpcStatus.INVALID_ARGUMENT, message);
    }
    if (size == 0) {
      size = DEFAULT_SIZE;
    }
  }
}
