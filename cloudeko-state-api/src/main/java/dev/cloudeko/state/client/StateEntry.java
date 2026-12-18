package dev.cloudeko.state.client;

import io.vertx.codegen.annotations.DataObject;
import io.vertx.codegen.json.annotations.JsonGen;
import io.vertx.core.json.JsonObject;
import java.time.Instant;

/**
 * An entry of a store: the value of a key, the etag of its last write, and when it expires.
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

  /**
   * @return the key, such as {@code anne/7}
   */
  public String getKey() {
    return key;
  }

  /**
   * Set the key.
   *
   * @param key the key
   * @return a reference to this, so the API can be used fluently
   */
  public StateEntry setKey(String key) {
    this.key = key;
    return this;
  }

  /**
   * @return the value: a {@code JsonObject}, a {@code JsonArray}, a {@code String}, a {@code Number}, a
   * {@code Boolean}, or {@code null} for the JSON value {@code null}
   */
  public Object getValue() {
    return value;
  }

  /**
   * Set the value.
   *
   * @param value the JSON value
   * @return a reference to this, so the API can be used fluently
   */
  public StateEntry setValue(Object value) {
    this.value = value;
    return this;
  }

  /**
   * @return the etag of the last write of the entry, which changes on every write
   */
  public String getEtag() {
    return etag;
  }

  /**
   * Set the etag.
   *
   * @param etag the etag
   * @return a reference to this, so the API can be used fluently
   */
  public StateEntry setEtag(String etag) {
    this.etag = etag;
    return this;
  }

  /**
   * @return when the entry expires, or {@code null} when it does not expire
   */
  public Instant getExpireTime() {
    return expireTime;
  }

  /**
   * Set when the entry expires.
   *
   * @param expireTime the time, or {@code null} when the entry does not expire
   * @return a reference to this, so the API can be used fluently
   */
  public StateEntry setExpireTime(Instant expireTime) {
    this.expireTime = expireTime;
    return this;
  }

  /**
   * @return a JSON representation of the entry
   */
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
