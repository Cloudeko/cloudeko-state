package dev.cloudeko.state.client;

import io.vertx.codegen.annotations.DataObject;
import io.vertx.codegen.json.annotations.JsonGen;
import io.vertx.core.json.JsonObject;

/**
 * Options for {@link StateStore#delete(String, DeleteOptions)}.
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

  public String getEtag() {
    return etag;
  }

  /**
   * Sets the etag that the key's entry must have for the delete to run, as {@link StateEntry#getEtag()} returns it.
   *
   * @param etag the etag
   * @return this
   */
  public DeleteOptions setEtag(String etag) {
    if (etag == null || etag.isEmpty()) {
      throw new IllegalArgumentException("Field 'etag' must not be empty.");
    }
    this.etag = etag;
    return this;
  }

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
