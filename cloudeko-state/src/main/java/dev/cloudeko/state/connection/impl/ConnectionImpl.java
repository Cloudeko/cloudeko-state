package dev.cloudeko.state.connection.impl;

import com.google.protobuf.Timestamp;
import com.google.protobuf.util.Timestamps;
import dev.cloudeko.state.connection.internal.Connection;
import dev.cloudeko.state.connection.internal.Entries;
import dev.cloudeko.state.driver.Store;
import io.vertx.core.Future;
import io.vertx.core.Promise;
import io.vertx.core.Vertx;
import io.vertx.core.json.JsonObject;
import io.vertx.ext.auth.User;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;

final class ConnectionImpl implements Connection {

  private static final int TOKEN_BYTES = 32;
  private static final SecureRandom RANDOM = new SecureRandom();

  private final Vertx vertx;
  private final String token;
  private final String storeName;
  private final Entries entries;
  private final Duration idleTimeout;
  private final Promise<Void> end = Promise.promise();
  private long timer = -1;
  private Instant expireTime;

  ConnectionImpl(Vertx vertx, String storeName, Store store, Duration idleTimeout) {
    byte[] tokenBytes = new byte[TOKEN_BYTES];
    RANDOM.nextBytes(tokenBytes);
    this.vertx = vertx;
    this.token = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
    this.storeName = storeName;
    this.entries = new EntriesImpl(store);
    this.idleTimeout = idleTimeout;
  }

  @Override
  public String getToken() {
    return token;
  }

  @Override
  public Entries getEntries() {
    return entries;
  }

  @Override
  public JsonObject principal() {
    return new JsonObject().put("store", storeName);
  }

  @Override
  public JsonObject attributes() {
    return new JsonObject();
  }

  @Override
  public User merge(User other) {
    throw new UnsupportedOperationException("A connection is the only user of its calls.");
  }

  @Override
  public dev.cloudeko.state.api.v1.Connection toProtobuf() {
    Timestamp expire = Timestamps.fromMillis(expireTime.toEpochMilli());
    dev.cloudeko.state.api.v1.Connection.Builder connection = dev.cloudeko.state.api.v1.Connection.newBuilder();
    return connection.setToken(token).setStore(storeName).setExpireTime(expire).build();
  }

  @Override
  public void restartIdleTimer() {
    cancelIdleTimer();
    expireTime = Instant.now().plus(idleTimeout);
    timer = vertx.setTimer(idleTimeout.toMillis(), _ -> end.tryComplete());
  }

  @Override
  public Future<Void> getEnd() {
    return end.future();
  }

  @Override
  public Future<Void> close() {
    cancelIdleTimer();
    end.tryComplete();
    return end.future();
  }

  private void cancelIdleTimer() {
    if (timer != -1) {
      vertx.cancelTimer(timer);
      timer = -1;
    }
  }
}
