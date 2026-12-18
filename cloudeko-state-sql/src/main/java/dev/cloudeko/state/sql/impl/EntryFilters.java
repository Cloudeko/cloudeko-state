package dev.cloudeko.state.sql.impl;

import static dev.cloudeko.database.filter.Filter.and;
import static dev.cloudeko.database.filter.Filter.eq;
import static dev.cloudeko.database.filter.Filter.gt;
import static dev.cloudeko.database.filter.Filter.gte;
import static dev.cloudeko.database.filter.Filter.isNull;
import static dev.cloudeko.database.filter.Filter.lt;
import static dev.cloudeko.database.filter.Filter.lte;
import static dev.cloudeko.database.filter.Filter.or;

import com.google.protobuf.ByteString;
import com.google.protobuf.util.Timestamps;
import dev.cloudeko.database.filter.Filter;
import java.nio.charset.StandardCharsets;
import java.time.Instant;

/**
 * The filters of the rows of one store in the table {@code entries}. A key is compared as its UTF-8 bytes, and a
 * prefix is the range of keys from the prefix to the prefix with its last {@code /} raised to {@code 0}.
 */
final class EntryFilters {

  private final String store;

  EntryFilters(String store) {
    this.store = store;
  }

  /**
   * @param key the key
   * @return the row of the key
   */
  Filter key(String key) {
    return and(eq("store", store), eq("key", ByteString.copyFromUtf8(key)));
  }

  /**
   * @param prefix the prefix, empty or ending with {@code /}
   * @return the rows whose keys start with the prefix, or every row of the store for an empty prefix
   */
  Filter prefix(String prefix) {
    if (prefix.isEmpty()) {
      return eq("store", store);
    }
    byte[] upperBound = prefix.getBytes(StandardCharsets.UTF_8);
    upperBound[upperBound.length - 1]++;
    Filter range = and(gte("key", ByteString.copyFromUtf8(prefix)), lt("key", ByteString.copyFrom(upperBound)));
    return and(eq("store", store), range);
  }

  /**
   * @param key the last key of the page before
   * @return the rows whose keys sort after the key
   */
  Filter after(String key) {
    return gt("key", ByteString.copyFromUtf8(key));
  }

  /**
   * @param now the time
   * @return the rows that do not expire, or expire after {@code now}
   */
  Filter live(Instant now) {
    return or(isNull("expire_time"), gt("expire_time", Timestamps.fromMillis(now.toEpochMilli())));
  }

  /**
   * @param now the time
   * @return the rows that expired at or before {@code now}
   */
  Filter pastExpiry(Instant now) {
    return lte("expire_time", Timestamps.fromMillis(now.toEpochMilli()));
  }

  /**
   * @param etag the etag of an entry, its revision as text
   * @return the rows with the revision, or no row when the etag is not a revision
   */
  Filter etag(String etag) {
    return eq("revision", revision(etag));
  }

  private long revision(String etag) {
    try {
      return Long.parseLong(etag);
    } catch (NumberFormatException failure) {
      return -1;
    }
  }
}
