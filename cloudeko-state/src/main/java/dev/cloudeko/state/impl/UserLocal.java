package dev.cloudeko.state.impl;

import io.vertx.core.internal.VertxBootstrap;
import io.vertx.core.spi.VertxServiceProvider;
import io.vertx.core.spi.context.storage.ContextLocal;
import io.vertx.ext.auth.User;

/**
 * Holds a call's {@link User} on its context. Vert.x loads it as a {@link VertxServiceProvider}, because a context
 * local must be registered before the Vert.x instance is created.
 */
public final class UserLocal implements VertxServiceProvider {

  static final ContextLocal<User> KEY = ContextLocal.registerLocal(User.class);

  @Override
  public void init(VertxBootstrap builder) {
  }
}
