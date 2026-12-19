package dev.cloudeko.state.client;

import io.vertx.codegen.annotations.DataObject;
import io.vertx.codegen.json.annotations.JsonGen;
import io.vertx.core.json.JsonObject;

/**
 * Options for a {@link StateClient}.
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

  public String getSocket() {
    return socket;
  }

  /**
   * Sets the path of the service's Unix domain socket. It is required.
   *
   * @param socket the path
   * @return this
   */
  public StateClientOptions setSocket(String socket) {
    if (socket == null || socket.isEmpty()) {
      throw new IllegalArgumentException("Field 'socket' must not be empty.");
    }
    this.socket = socket;
    return this;
  }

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
