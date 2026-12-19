package dev.cloudeko.state;

import io.vertx.codegen.annotations.DataObject;
import io.vertx.codegen.json.annotations.JsonGen;
import io.vertx.core.json.JsonObject;

/**
 * Options for a {@link StateService}.
 */
@DataObject
@JsonGen(publicConverter = false)
public class StateServiceOptions {

  private String dataDirectory;
  private String socket;

  public StateServiceOptions() {
  }

  public StateServiceOptions(StateServiceOptions other) {
    dataDirectory = other.dataDirectory;
    socket = other.socket;
  }

  public StateServiceOptions(JsonObject json) {
    this();
    StateServiceOptionsConverter.fromJson(json, this);
  }

  public String getDataDirectory() {
    return dataDirectory;
  }

  /**
   * Sets the data folder's path. The folder holds the files of the {@code sqlite:} stores and nothing else, and the
   * service creates it when it is missing. It is required.
   *
   * @param dataDirectory the path
   * @return this
   */
  public StateServiceOptions setDataDirectory(String dataDirectory) {
    if (dataDirectory == null || dataDirectory.isEmpty()) {
      throw new IllegalArgumentException("Field 'dataDirectory' must not be empty.");
    }
    this.dataDirectory = dataDirectory;
    return this;
  }

  public String getSocket() {
    return socket;
  }

  /**
   * Sets the path of the service's Unix domain socket, in a folder that exists. It is required.
   *
   * @param socket the path
   * @return this
   */
  public StateServiceOptions setSocket(String socket) {
    if (socket == null || socket.isEmpty()) {
      throw new IllegalArgumentException("Field 'socket' must not be empty.");
    }
    this.socket = socket;
    return this;
  }

  public JsonObject toJson() {
    JsonObject json = new JsonObject();
    StateServiceOptionsConverter.toJson(this, json);
    return json;
  }

  @Override
  public String toString() {
    return toJson().encode();
  }
}
