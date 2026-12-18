package dev.cloudeko.state.client;

import io.vertx.codegen.annotations.DataObject;
import io.vertx.codegen.json.annotations.JsonGen;
import io.vertx.core.json.JsonObject;

/**
 * Configuration for {@link StateStore#delete(String, DeleteOptions)}: the condition of the delete.
 */
@DataObject
@JsonGen(publicConverter = false)
public class DeleteOptions {

  private String etag;

  public DeleteOptions() {
  }

  public DeleteOptions(DeleteOptions other) {
    etag = other.etag;
  }

  public DeleteOptions(JsonObject json) {
    this();
    DeleteOptionsConverter.fromJson(json, this);
  }

  /**
   * @return the etag that the entry must have, or {@code null} when it is not set
   */
  public String getEtag() {
    return etag;
  }

  /**
   * Set the etag that the entry of the key must have for the delete to run, as {@link StateEntry#getEtag()} returned
   * it.
   *
   * @param etag the etag
   * @return a reference to this, so the API can be used fluently
   */
  public DeleteOptions setEtag(String etag) {
    if (etag == null || etag.isEmpty()) {
      throw new IllegalArgumentException("Field 'etag' must not be empty.");
    }
    this.etag = etag;
    return this;
  }

  /**
   * @return a JSON representation of the options
   */
  public JsonObject toJson() {
    JsonObject json = new JsonObject();
    DeleteOptionsConverter.toJson(this, json);
    return json;
  }

  @Override
  public String toString() {
    return toJson().encode();
  }
}
