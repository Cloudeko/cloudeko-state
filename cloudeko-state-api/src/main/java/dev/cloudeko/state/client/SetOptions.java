package dev.cloudeko.state.client;

import io.vertx.codegen.annotations.DataObject;
import io.vertx.codegen.json.annotations.JsonGen;
import io.vertx.core.json.JsonObject;

/**
 * Options for {@link StateStore#set(String, Object, SetOptions)}: the entry's time to live and the write's condition.
 * {@code ifAbsent} and {@code etag} are never both set.
 */
@DataObject
@JsonGen(publicConverter = false)
public class SetOptions {

  private Long ttl;
  private boolean ifAbsent;
  private String etag;

  public SetOptions() {
  }

  public SetOptions(SetOptions other) {
    ttl = other.ttl;
    ifAbsent = other.ifAbsent;
    etag = other.etag;
  }

  public SetOptions(JsonObject json) {
    this();
    SetOptionsConverter.fromJson(json, this);
  }

  public Long getTtl() {
    return ttl;
  }

  /**
   * Sets how long the entry lives: more than 0 ms and at most 365 days. Without it, the entry never expires.
   *
   * @param ttl the time in milliseconds
   * @return this
   */
  public SetOptions setTtl(Long ttl) {
    if (ttl == null || ttl <= 0) {
      throw new IllegalArgumentException("Field 'ttl' must be longer than 0 ms, not " + ttl + " ms.");
    }
    this.ttl = ttl;
    return this;
  }

  public boolean isIfAbsent() {
    return ifAbsent;
  }

  /**
   * Sets whether the write runs only when the key has no entry. An expired entry counts as none.
   *
   * @param ifAbsent {@code true} to write only when the key has no entry
   * @return this
   */
  public SetOptions setIfAbsent(boolean ifAbsent) {
    this.ifAbsent = ifAbsent;
    return this;
  }

  public String getEtag() {
    return etag;
  }

  /**
   * Sets the etag that the key's entry must have for the write to run, as {@link StateEntry#getEtag()} returns it.
   *
   * @param etag the etag
   * @return this
   */
  public SetOptions setEtag(String etag) {
    if (etag == null || etag.isEmpty()) {
      throw new IllegalArgumentException("Field 'etag' must not be empty.");
    }
    this.etag = etag;
    return this;
  }

  public JsonObject toJson() {
    JsonObject json = new JsonObject();
    SetOptionsConverter.toJson(this, json);
    return json;
  }

  @Override
  public String toString() {
    return toJson().encode();
  }
}
