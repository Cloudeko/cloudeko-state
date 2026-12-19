package dev.cloudeko.state.driver;

import io.vertx.core.Future;
import io.vertx.core.Vertx;

/**
 * What a backend opens with, in normal form: its URL and credentials. Equal specifications name one backend with the
 * same credentials, and their connections share it. {@link Object#toString() toString()} never shows a password.
 */
public interface BackendSpecification {

  /**
   * Opens the backend: connects, and creates or upgrades its tables when it has any. It fails with a
   * {@link io.vertx.grpc.server.StatusException}: {@code UNAVAILABLE} when the backend cannot be used, and
   * {@code PERMISSION_DENIED} when it refuses the credentials. The message names the backend and the user, never the
   * backend's own error, which goes only to the log.
   *
   * @param vertx the service's Vert.x instance
   * @return the open backend, or a failure as listed above
   */
  Future<Backend> connect(Vertx vertx);
}
