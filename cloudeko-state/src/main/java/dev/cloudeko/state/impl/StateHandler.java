package dev.cloudeko.state.impl;

import dev.cloudeko.state.connection.internal.Connection;
import io.vertx.core.Handler;
import io.vertx.core.Vertx;
import io.vertx.grpc.common.GrpcStatus;
import io.vertx.grpc.server.GrpcServerRequest;
import io.vertx.grpc.server.GrpcServerResponse;
import io.vertx.grpc.server.StatusException;
import java.lang.System.Logger.Level;

/**
 * The base of the handlers of the methods of {@code cloudeko.state.v1.StateService}. A request that is not valid
 * throws a {@link io.vertx.grpc.server.StatusException} with {@code INVALID_ARGUMENT} from its message handler, which
 * Vert.x turns into the status of the call.
 *
 * @param <Request> the request of the method
 * @param <Response> the response of the method
 */
abstract class StateHandler<Request, Response> implements Handler<GrpcServerRequest<Request, Response>> {

  private static final System.Logger LOGGER = System.getLogger(StateHandler.class.getName());
  private static final String INTERNAL_MESSAGE = "The backend failed.";

  /**
   * Returns the connection that the {@link AuthenticationHandler} authenticated for the call, and starts its idle
   * timeout again.
   *
   * @return the connection of the call
   */
  protected Connection connection() {
    Connection connection = (Connection) UserLocal.KEY.get(Vertx.currentContext());
    connection.restartIdleTimer();
    return connection;
  }

  /**
   * Ends a call that failed. A {@link StatusException} gives the status and the message of the call. Any other failure
   * gives {@code INTERNAL} and the message {@code The backend failed.}, and goes only to the log, because a backend's
   * message may hold anything.
   *
   * @param response the response of the call
   * @param failure the failure
   */
  protected void fail(GrpcServerResponse<?, ?> response, Throwable failure) {
    if (failure instanceof StatusException) {
      response.fail(failure);
      return;
    }
    LOGGER.log(Level.WARNING, "A call failed.", failure);
    response.status(GrpcStatus.INTERNAL).statusMessage(INTERNAL_MESSAGE).end();
  }
}
