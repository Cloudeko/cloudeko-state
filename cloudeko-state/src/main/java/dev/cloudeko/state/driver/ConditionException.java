package dev.cloudeko.state.driver;

import io.vertx.core.VertxException;

/**
 * The condition of a write or a delete does not hold.
 */
public final class ConditionException extends VertxException {

  public ConditionException(String key) {
    super("The condition on key '" + key + "' does not hold.", true);
  }
}
