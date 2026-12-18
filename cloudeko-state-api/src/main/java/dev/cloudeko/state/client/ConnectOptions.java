package dev.cloudeko.state.client;

import io.vertx.codegen.annotations.DataObject;
import io.vertx.codegen.annotations.GenIgnore;
import io.vertx.codegen.json.annotations.JsonGen;
import io.vertx.core.json.JsonObject;

/**
 * Configuration for a connection to a store: its driver, and the URL and the credentials of its backend. The JSON of
 * the options never has the password, and neither has {@link #toString()}.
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

  /**
   * @return the driver of the store, or {@code null} when it is not set
   */
  public StoreDriver getDriver() {
    return driver;
  }

  /**
   * Set the driver of the store. It is required.
   *
   * @param driver the driver
   * @return a reference to this, so the API can be used fluently
   */
  public ConnectOptions setDriver(StoreDriver driver) {
    if (driver == null) {
      throw new IllegalArgumentException("Field 'driver' must not be null.");
    }
    this.driver = driver;
    return this;
  }

  /**
   * @return the URL of the backend, or {@code null} when it is not set
   */
  public String getUrl() {
    return url;
  }

  /**
   * Set the URL of the backend, such as {@code redis://localhost:6379/0}, {@code sqlite:orders.db} or
   * {@code postgresql://db.example.com:5432/orders}. It is required for {@link StoreDriver#REDIS} and
   * {@link StoreDriver#SQL}, and must not be set for {@link StoreDriver#MEMORY}. It must not contain a user or a
   * password.
   *
   * @param url the URL
   * @return a reference to this, so the API can be used fluently
   */
  public ConnectOptions setUrl(String url) {
    if (url == null || url.isEmpty()) {
      throw new IllegalArgumentException("Field 'url' must not be empty.");
    }
    this.url = url;
    return this;
  }

  /**
   * @return the user that logs in to the backend, or {@code null} when it is not set
   */
  public String getUsername() {
    return username;
  }

  /**
   * Set the user that logs in to the backend. A SQL server requires it. It must not be set for
   * {@link StoreDriver#MEMORY} and for a {@code sqlite:} URL.
   *
   * @param username the user
   * @return a reference to this, so the API can be used fluently
   */
  public ConnectOptions setUsername(String username) {
    if (username == null || username.isEmpty()) {
      throw new IllegalArgumentException("Field 'username' must not be empty.");
    }
    this.username = username;
    return this;
  }

  /**
   * @return the password that logs in to the backend, or {@code null} when it is not set
   */
  @GenIgnore
  public String getPassword() {
    return password;
  }

  /**
   * Set the password that logs in to the backend. It must not be set for {@link StoreDriver#MEMORY} and for a
   * {@code sqlite:} URL. The JSON of the options never has it.
   *
   * @param password the password
   * @return a reference to this, so the API can be used fluently
   */
  @GenIgnore
  public ConnectOptions setPassword(String password) {
    if (password == null || password.isEmpty()) {
      throw new IllegalArgumentException("Field 'password' must not be empty.");
    }
    this.password = password;
    return this;
  }

  /**
   * @return how long the connection lives without a call, in milliseconds, or {@code null} when it is not set
   */
  public Long getIdleTimeout() {
    return idleTimeout;
  }

  /**
   * Set how long the connection lives without a call: 10 s to 24 h. When it is not set, the service gives the
   * connection 15 min.
   *
   * @param idleTimeout the time in milliseconds
   * @return a reference to this, so the API can be used fluently
   */
  public ConnectOptions setIdleTimeout(Long idleTimeout) {
    if (idleTimeout == null || idleTimeout <= 0) {
      throw new IllegalArgumentException("Field 'idleTimeout' must be longer than 0 ms, not " + idleTimeout + " ms.");
    }
    this.idleTimeout = idleTimeout;
    return this;
  }

  /**
   * @return a JSON representation of the options, without the password
   */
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
