package dev.cloudeko.state;

import io.vertx.codegen.annotations.DataObject;
import io.vertx.codegen.json.annotations.JsonGen;
import io.vertx.core.json.JsonObject;

/**
 * Configuration for a {@link StateService}: its data folder and its socket.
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

  /**
   * @return the path of the data folder, or {@code null} when it is not set
   */
  public String getDataDirectory() {
    return dataDirectory;
  }

  /**
   * Set the path of the data folder, which holds the files of the {@code sqlite:} stores and nothing else. The service
   * creates it when it is missing. It is required.
   *
   * @param dataDirectory the path of the folder
   * @return a reference to this, so the API can be used fluently
   */
  public StateServiceOptions setDataDirectory(String dataDirectory) {
    if (dataDirectory == null || dataDirectory.isEmpty()) {
      throw new IllegalArgumentException("Field 'dataDirectory' must not be empty.");
    }
    this.dataDirectory = dataDirectory;
    return this;
  }

  /**
   * @return the path of the Unix domain socket, or {@code null} when it is not set
   */
  public String getSocket() {
    return socket;
  }

  /**
   * Set the path of the Unix domain socket that the service listens on, in a folder that exists. It is required.
   *
   * @param socket the path of the socket
   * @return a reference to this, so the API can be used fluently
   */
  public StateServiceOptions setSocket(String socket) {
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
    StateServiceOptionsConverter.toJson(this, json);
    return json;
  }

  @Override
  public String toString() {
    return toJson().encode();
  }
}
