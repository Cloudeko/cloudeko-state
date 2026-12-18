package dev.cloudeko.state.impl;

import io.vertx.core.internal.VertxBootstrap;
import io.vertx.core.spi.VertxServiceProvider;
import io.vertx.core.spi.context.storage.ContextLocal;
import io.vertx.ext.auth.User;

/**
 * The context local that holds the {@link User} of a call, which the {@link AuthenticationHandler} puts on the context
 * of the call and the methods of the service read. Vert.x loads it as a {@link VertxServiceProvider} when it creates
 * an instance, because a context local must be registered before the instance that holds it.
 */
public final class UserLocal implements VertxServiceProvider {

  /**
   * The key of the user of a call.
   */
  static final ContextLocal<User> KEY = ContextLocal.registerLocal(User.class);

  @Override
  public void init(VertxBootstrap builder) {
  }
}
