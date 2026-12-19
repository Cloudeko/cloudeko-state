package dev.cloudeko.state.redis;

import dev.cloudeko.state.api.v1.ConnectRequest;
import dev.cloudeko.state.driver.BackendSpecification;
import dev.cloudeko.state.driver.Credentials;
import dev.cloudeko.state.driver.ServerDriver;
import dev.cloudeko.state.redis.impl.RedisSpecification;
import java.net.URI;
import java.nio.file.Path;

/**
 * The {@code redis} driver, at URLs such as {@code redis://localhost:6379/0}, or {@code rediss://} with TLS. A URL
 * without a port gets 6379. A backend is one Redis client with a pool of at most 8 connections. It connects once before
 * it returns, so a server that cannot be reached or refuses the credentials fails the {@code Connect}.
 */
public final class RedisDriver extends ServerDriver {

  private static final int DEFAULT_PORT = 6379;

  @Override
  public String getName() {
    return "redis";
  }

  @Override
  public BackendSpecification readSpecification(ConnectRequest request, Path dataDirectory) {
    URI url = readServerUrl("redis.url", request.getRedis().getUrl(), DEFAULT_PORT);
    if (!url.getScheme().equals("redis") && !url.getScheme().equals("rediss")) {
      String message = "Field 'redis.url' must be a 'redis://' or 'rediss://' URL, not '" + url + "'.";
      throw new IllegalArgumentException(message);
    }
    Credentials credentials = new Credentials(request.getRedis().getUsername(), request.getRedis().getPassword());
    return new RedisSpecification(url.toString(), credentials);
  }
}
