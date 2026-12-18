package dev.cloudeko.state.driver;

import io.vertx.core.Future;
import io.vertx.core.Vertx;

/**
 * What a backend is opened with, in its normal form: its URL and its credentials. Two specifications are equal when
 * they name the same backend with the same credentials, and connections with equal specifications share one backend.
 * {@link Object#toString() toString()} never shows a password.
 */
public interface BackendSpecification {

  /**
   * Opens the backend: connects to it, and creates or upgrades its tables when it has any. The future fails with a
   * {@link io.vertx.grpc.server.StatusException}: {@code UNAVAILABLE} when the backend cannot be used, and
   * {@code PERMISSION_DENIED} when it refuses the credentials. Its message names the backend and the user, never the
   * text of the backend, which goes only to the log.
   *
   * @param vertx the Vert.x instance of the service
   * @return the open backend, or a failure as listed above
   */
  Future<Backend> connect(Vertx vertx);
}
