package dev.cloudeko.state.redis.impl;

import dev.cloudeko.state.driver.Backend;
import dev.cloudeko.state.driver.Store;
import io.vertx.core.Future;
import io.vertx.redis.client.Redis;

/**
 * A {@link Backend} over one Redis client. The entries stay in Redis when it closes.
 */
final class RedisBackend implements Backend {

  private final Redis client;

  RedisBackend(Redis client) {
    this.client = client;
  }

  @Override
  public Store store(String name) {
    return new RedisStore(client, name);
  }

  @Override
  public Future<Void> close() {
    return client.close();
  }
}
