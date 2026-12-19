package dev.cloudeko.state.client;

import io.vertx.core.VertxException;
import io.vertx.grpc.common.GrpcStatus;

/**
 * A call that the service refused, with its gRPC status and message. A failure that is not the service's, such as a
 * service that does not run, is the one Vert.x gives.
 */
public final class StateException extends VertxException {

  private final GrpcStatus status;

  public StateException(GrpcStatus status, String message) {
    super(message, true);
    this.status = status;
  }

  /**
   * Returns the call's status, such as {@link GrpcStatus#NOT_FOUND}.
   *
   * @return the status
   */
  public GrpcStatus getStatus() {
    return status;
  }
}
