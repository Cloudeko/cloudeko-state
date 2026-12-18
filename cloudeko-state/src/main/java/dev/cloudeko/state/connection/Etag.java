package dev.cloudeko.state.connection;

import io.vertx.grpc.common.GrpcStatus;
import io.vertx.grpc.server.StatusException;

/**
 * The etag of the {@code condition} of a request: the etag that the entry must have for the write or the delete to
 * run.
 *
 * @param etag the etag, not empty
 */
public record Etag(String etag) {

  /**
   * @throws StatusException with {@code INVALID_ARGUMENT} when the etag is empty
   */
  public Etag {
    if (etag.isEmpty()) {
      throw new StatusException(GrpcStatus.INVALID_ARGUMENT, "Field 'condition.etag' must not be empty.");
    }
  }
}
