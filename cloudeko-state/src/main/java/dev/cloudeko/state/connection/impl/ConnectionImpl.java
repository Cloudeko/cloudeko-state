package dev.cloudeko.state.connection.impl;

import com.google.protobuf.Timestamp;
import com.google.protobuf.util.Timestamps;
import dev.cloudeko.state.connection.internal.Connection;
import dev.cloudeko.state.driver.Store;
import io.vertx.core.Future;
import io.vertx.core.Vertx;
import io.vertx.core.json.JsonObject;
import io.vertx.ext.auth.User;
import java.lang.System.Logger.Level;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;

/**
 * A {@link Connection} with its store, its idle timer, and a token of 32 random bytes.
 */
final class ConnectionImpl implements Connection {

  private static final System.Logger LOGGER = System.getLogger(ConnectionImpl.class.getName());
  private static final int TOKEN_LENGTH = 32;
  private static final SecureRandom RANDOM = new SecureRandom();

  private final Vertx vertx;
  private final BackendReferenceImpl backend;
  private final String token;
  private final String storeName;
  private final Store store;
  private final Duration idleTimeout;
  private long timer = -1;
  private Instant expireTime;

  ConnectionImpl(Vertx vertx, BackendReferenceImpl backend, String storeName, Store store, Duration idleTimeout) {
    byte[] tokenBytes = new byte[TOKEN_LENGTH];
    RANDOM.nextBytes(tokenBytes);
    this.vertx = vertx;
    this.backend = backend;
    this.token = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
    this.storeName = storeName;
    this.store = store;
    this.idleTimeout = idleTimeout;
  }

  @Override
  public String getToken() {
    return token;
  }

  @Override
  public Store getStore() {
    return store;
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
    var connection = dev.cloudeko.state.api.v1.Connection.newBuilder().setToken(token).setStore(storeName);
    return connection.setExpireTime(expire).build();
  }

  @Override
  public void restartIdleTimer() {
    cancelIdleTimer();
    expireTime = Instant.now().plus(idleTimeout);
    timer = vertx.setTimer(idleTimeout.toMillis(), _ -> expire());
  }

  @Override
  public Future<Void> close() {
    cancelIdleTimer();
    return backend.remove(this);
  }

  /**
   * Cancels the idle timer, when the connection ends.
   */
  void cancelIdleTimer() {
    if (timer != -1) {
      vertx.cancelTimer(timer);
      timer = -1;
    }
  }

  private void expire() {
    close().onFailure(failure -> LOGGER.log(Level.WARNING, "A connection failed to end.", failure));
  }
}
