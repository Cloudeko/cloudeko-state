package dev.cloudeko.state.connection.internal;

import dev.cloudeko.state.driver.Store;
import io.vertx.core.Future;
import io.vertx.ext.auth.User;

/**
 * A live connection to one store of a backend. It is the {@link User} of the calls that carry its token: its
 * principal is {@code {"store": <STORE>}}, and it has no attributes. It ends after its idle timeout without a call.
 */
public interface Connection extends User {

  /**
   * @return the token of the connection: 32 random bytes in base64url
   */
  String getToken();

  /**
   * @return the store of the connection
   */
  Store getStore();

  /**
   * @return the connection as {@code Connect} returns it: its token, its store and when it expires
   */
  dev.cloudeko.state.api.v1.Connection toProtobuf();

  /**
   * Starts the idle timeout again, at a call of the connection.
   */
  void restartIdleTimer();

  /**
   * Ends the connection, and closes its backend when it was the last connection of the backend.
   *
   * @return done once the connection ended
   */
  Future<Void> close();
}
