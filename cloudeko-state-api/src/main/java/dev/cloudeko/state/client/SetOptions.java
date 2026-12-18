package dev.cloudeko.state.client;

import io.vertx.codegen.annotations.DataObject;
import io.vertx.codegen.json.annotations.JsonGen;
import io.vertx.core.json.JsonObject;

/**
 * Configuration for {@link StateStore#set(String, Object, SetOptions)}: how long the entry lives, and the condition of
 * the write. {@code ifAbsent} and {@code etag} are not both set.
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

  /**
   * @return how long the entry lives, in milliseconds, or {@code null} when it is not set
   */
  public Long getTtl() {
    return ttl;
  }

  /**
   * Set how long the entry lives: longer than 0 ms and at most 365 days. When it is not set, the entry does not
   * expire.
   *
   * @param ttl the time in milliseconds
   * @return a reference to this, so the API can be used fluently
   */
  public SetOptions setTtl(Long ttl) {
    if (ttl == null || ttl <= 0) {
      throw new IllegalArgumentException("Field 'ttl' must be longer than 0 ms, not " + ttl + " ms.");
    }
    this.ttl = ttl;
    return this;
  }

  /**
   * @return whether the write runs only when the key has no entry
   */
  public boolean isIfAbsent() {
    return ifAbsent;
  }

  /**
   * Set whether the write runs only when the key has no entry. An entry past its expiry counts as absent.
   *
   * @param ifAbsent {@code true} to write only when the key has no entry
   * @return a reference to this, so the API can be used fluently
   */
  public SetOptions setIfAbsent(boolean ifAbsent) {
    this.ifAbsent = ifAbsent;
    return this;
  }

  /**
   * @return the etag that the entry must have, or {@code null} when it is not set
   */
  public String getEtag() {
    return etag;
  }

  /**
   * Set the etag that the entry of the key must have for the write to run, as {@link StateEntry#getEtag()} returned
   * it.
   *
   * @param etag the etag
   * @return a reference to this, so the API can be used fluently
   */
  public SetOptions setEtag(String etag) {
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
    SetOptionsConverter.toJson(this, json);
    return json;
  }

  @Override
  public String toString() {
    return toJson().encode();
  }
}
