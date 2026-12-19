package dev.cloudeko.state.driver;

import io.vertx.core.VertxException;

/**
 * A write or a delete whose condition does not hold.
 */
public final class ConditionException extends VertxException {

  public ConditionException(String key) {
    super("The condition on key '" + key + "' does not hold.", true);
  }
}
