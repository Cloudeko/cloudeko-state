package dev.cloudeko.state.driver;

import com.google.protobuf.InvalidProtocolBufferException;
import com.google.protobuf.Value;
import com.google.protobuf.util.JsonFormat;
import com.google.protobuf.util.Timestamps;
import dev.cloudeko.state.api.v1.Entry;
import io.vertx.core.buffer.Buffer;
import java.nio.charset.StandardCharsets;
import java.time.Instant;

/**
 * A store's entry.
 *
 * @param key the key
 * @param json the value as JSON text
 * @param etag the etag of the entry's last write
 * @param expireTime when the entry expires, or {@code null} when it never does
 */
public record StoreEntry(String key, Buffer json, String etag, Instant expireTime) {

  /**
   * Returns whether the entry is live at a time.
   *
   * @param now the time
   * @return {@code true} when the entry never expires, or expires after {@code now}
   */
  public boolean isLive(Instant now) {
    return expireTime == null || expireTime.isAfter(now);
  }

  /**
   * Returns the entry as the service's calls return it.
   *
   * @return the entry
   * @throws IllegalStateException when the value is not JSON
   */
  public Entry toProtobuf() {
    Value.Builder value = Value.newBuilder();
    try {
      JsonFormat.parser().merge(json.toString(StandardCharsets.UTF_8), value);
    } catch (InvalidProtocolBufferException failure) {
      throw new IllegalStateException("A store returned a value that is not JSON.", failure);
    }
    Entry.Builder entry = Entry.newBuilder().setKey(key).setValue(value).setEtag(etag);
    if (expireTime != null) {
      entry.setExpireTime(Timestamps.fromMillis(expireTime.toEpochMilli()));
    }
    return entry.build();
  }
}
