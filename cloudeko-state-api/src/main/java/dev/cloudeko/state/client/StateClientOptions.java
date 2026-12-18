package dev.cloudeko.state.client;

import io.vertx.codegen.annotations.DataObject;
import io.vertx.codegen.json.annotations.JsonGen;
import io.vertx.core.json.JsonObject;

/**
 * Configuration for a {@link StateClient}: the socket of the service.
 */
@DataObject
@JsonGen(publicConverter = false)
public class StateClientOptions {

  private String socket;

  public StateClientOptions() {
  }

  public StateClientOptions(StateClientOptions other) {
    socket = other.socket;
  }

  public StateClientOptions(JsonObject json) {
    this();
    StateClientOptionsConverter.fromJson(json, this);
  }

  /**
   * @return the path of the Unix domain socket of the service, or {@code null} when it is not set
   */
  public String getSocket() {
    return socket;
  }

  /**
   * Set the path of the Unix domain socket that the service listens on. It is required.
   *
   * @param socket the path of the socket
   * @return a reference to this, so the API can be used fluently
   */
  public StateClientOptions setSocket(String socket) {
    if (socket == null || socket.isEmpty()) {
      throw new IllegalArgumentException("Field 'socket' must not be empty.");
    }
    this.socket = socket;
    return this;
  }

  /**
   * @return a JSON representation of the options
   */
  public JsonObject toJson() {
    JsonObject json = new JsonObject();
    StateClientOptionsConverter.toJson(this, json);
    return json;
  }

  @Override
  public String toString() {
    return toJson().encode();
  }
}
