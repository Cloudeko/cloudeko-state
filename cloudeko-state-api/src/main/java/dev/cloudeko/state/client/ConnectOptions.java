package dev.cloudeko.state.client;

import io.vertx.codegen.annotations.DataObject;
import io.vertx.codegen.annotations.GenIgnore;
import io.vertx.codegen.json.annotations.JsonGen;
import io.vertx.core.json.JsonObject;

/**
 * Options to connect to a store: its driver, and its backend's URL and credentials. Neither {@link #toJson()} nor
 * {@link #toString()} shows the password.
 */
@DataObject
@JsonGen(publicConverter = false)
public class ConnectOptions {

  private StoreDriver driver;
  private String url;
  private String username;
  private String password;
  private Long idleTimeout;

  public ConnectOptions() {
  }

  public ConnectOptions(ConnectOptions other) {
    driver = other.driver;
    url = other.url;
    username = other.username;
    password = other.password;
    idleTimeout = other.idleTimeout;
  }

  public ConnectOptions(JsonObject json) {
    this();
    ConnectOptionsConverter.fromJson(json, this);
  }

  public StoreDriver getDriver() {
    return driver;
  }

  /**
   * Sets the store's driver. It is required.
   *
   * @param driver the driver
   * @return this
   */
  public ConnectOptions setDriver(StoreDriver driver) {
    if (driver == null) {
      throw new IllegalArgumentException("Field 'driver' must not be null.");
    }
    this.driver = driver;
    return this;
  }

  public String getUrl() {
    return url;
  }

  /**
   * Sets the backend's URL, such as {@code redis://localhost:6379/0}, {@code sqlite:orders.db} or
   * {@code postgresql://db.example.com:5432/orders}. {@link StoreDriver#REDIS} and {@link StoreDriver#SQL} require it,
   * and {@link StoreDriver#MEMORY} refuses it. It must not hold a user or a password.
   *
   * @param url the URL
   * @return this
   */
  public ConnectOptions setUrl(String url) {
    if (url == null || url.isEmpty()) {
      throw new IllegalArgumentException("Field 'url' must not be empty.");
    }
    this.url = url;
    return this;
  }

  public String getUsername() {
    return username;
  }

  /**
   * Sets the user that logs in to the backend. A SQL server requires it. {@link StoreDriver#MEMORY} and a
   * {@code sqlite:} URL refuse it.
   *
   * @param username the user
   * @return this
   */
  public ConnectOptions setUsername(String username) {
    if (username == null || username.isEmpty()) {
      throw new IllegalArgumentException("Field 'username' must not be empty.");
    }
    this.username = username;
    return this;
  }

  @GenIgnore
  public String getPassword() {
    return password;
  }

  /**
   * Sets the user's password. {@link StoreDriver#MEMORY} and a {@code sqlite:} URL refuse it.
   *
   * @param password the password
   * @return this
   */
  @GenIgnore
  public ConnectOptions setPassword(String password) {
    if (password == null || password.isEmpty()) {
      throw new IllegalArgumentException("Field 'password' must not be empty.");
    }
    this.password = password;
    return this;
  }

  public Long getIdleTimeout() {
    return idleTimeout;
  }

  /**
   * Sets how long the connection lives without a call, from 10 s to 24 h. The service's default is 15 min.
   *
   * @param idleTimeout the time in milliseconds
   * @return this
   */
  public ConnectOptions setIdleTimeout(Long idleTimeout) {
    if (idleTimeout == null || idleTimeout <= 0) {
      throw new IllegalArgumentException("Field 'idleTimeout' must be longer than 0 ms, not " + idleTimeout + " ms.");
    }
    this.idleTimeout = idleTimeout;
    return this;
  }

  public JsonObject toJson() {
    JsonObject json = new JsonObject();
    ConnectOptionsConverter.toJson(this, json);
    return json;
  }

  @Override
  public String toString() {
    return toJson().encode();
  }
}
