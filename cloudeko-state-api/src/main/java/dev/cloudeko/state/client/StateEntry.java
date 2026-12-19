package dev.cloudeko.state.client;

import io.vertx.codegen.annotations.DataObject;
import io.vertx.codegen.json.annotations.JsonGen;
import io.vertx.core.json.JsonObject;
import java.time.Instant;

/**
 * A store's entry: a key's value, its etag and when it expires.
 */
@DataObject
@JsonGen(publicConverter = false)
public class StateEntry {

  private String key;
  private Object value;
  private String etag;
  private Instant expireTime;

  public StateEntry() {
  }

  public StateEntry(StateEntry other) {
    key = other.key;
    value = other.value;
    etag = other.etag;
    expireTime = other.expireTime;
  }

  public StateEntry(JsonObject json) {
    this();
    StateEntryConverter.fromJson(json, this);
  }

  public String getKey() {
    return key;
  }

  public StateEntry setKey(String key) {
    this.key = key;
    return this;
  }

  /**
   * Returns the value: a {@code JsonObject}, a {@code JsonArray}, a {@code String}, a {@code Number}, a
   * {@code Boolean}, or {@code null} for the JSON {@code null}.
   *
   * @return the value
   */
  public Object getValue() {
    return value;
  }

  public StateEntry setValue(Object value) {
    this.value = value;
    return this;
  }

  /**
   * Returns the etag, which every write changes.
   *
   * @return the etag
   */
  public String getEtag() {
    return etag;
  }

  public StateEntry setEtag(String etag) {
    this.etag = etag;
    return this;
  }

  /**
   * Returns when the entry expires.
   *
   * @return the time, or {@code null} when the entry never expires
   */
  public Instant getExpireTime() {
    return expireTime;
  }

  public StateEntry setExpireTime(Instant expireTime) {
    this.expireTime = expireTime;
    return this;
  }

  public JsonObject toJson() {
    JsonObject json = new JsonObject();
    StateEntryConverter.toJson(this, json);
    return json;
  }

  @Override
  public String toString() {
    return toJson().encode();
  }
}
