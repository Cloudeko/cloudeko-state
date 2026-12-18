package dev.cloudeko.state.connection;

import io.vertx.grpc.common.GrpcStatus;
import io.vertx.grpc.server.StatusException;
import java.util.regex.Pattern;

/**
 * The name of a store: 1 to 63 lower-case letters, digits and {@code -}, starting with a letter.
 *
 * @param name the name
 */
public record StoreName(String name) {

  private static final Pattern NAME = Pattern.compile("[a-z][a-z0-9-]{0,62}");

  /**
   * @throws StatusException with {@code INVALID_ARGUMENT} when the name is not a name of a store
   */
  public StoreName {
    if (!NAME.matcher(name).matches()) {
      String message = "Field 'store' must be 1 to 63 lower-case letters, digits and '-', starting with a letter, not '" + name
          + "'.";
      throw new StatusException(GrpcStatus.INVALID_ARGUMENT, message);
    }
  }
}
