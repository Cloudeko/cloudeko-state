package dev.cloudeko.state.connection.internal;

import io.vertx.core.Future;
import io.vertx.ext.auth.User;

/**
 * A live connection to one store. It is the {@link User} of the calls that carry its token, with the principal
 * {@code {"store": <STORE>}} and no attributes.
 */
public interface Connection extends User {

  /**
   * Returns the token: 32 random bytes in base64url.
   *
   * @return the token
   */
  String getToken();

  Entries getEntries();

  dev.cloudeko.state.api.v1.Connection toProtobuf();

  void restartIdleTimer();

  /**
   * Returns the connection's end, which completes once it closes or times out.
   *
   * @return the end, which never fails
   */
  Future<Void> getEnd();

  /**
   * Ends the connection. Closing it again changes nothing.
   *
   * @return the end
   */
  Future<Void> close();
}
