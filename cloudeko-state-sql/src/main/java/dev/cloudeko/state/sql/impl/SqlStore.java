package dev.cloudeko.state.sql.impl;

import static dev.cloudeko.database.filter.Filter.and;
import static dev.cloudeko.database.filter.Filter.eq;
import static dev.cloudeko.database.filter.Filter.gt;
import static dev.cloudeko.database.filter.Filter.isNull;
import static dev.cloudeko.database.filter.Filter.lt;
import static dev.cloudeko.database.filter.Filter.lte;
import static dev.cloudeko.database.filter.Filter.or;

import com.google.protobuf.ByteString;
import com.google.protobuf.Timestamp;
import com.google.protobuf.util.Timestamps;
import dev.cloudeko.data.Conflict;
import dev.cloudeko.data.DuplicateKeyException;
import dev.cloudeko.data.Table;
import dev.cloudeko.database.UpdateQuery;
import dev.cloudeko.database.filter.Filter;
import dev.cloudeko.state.driver.Condition;
import dev.cloudeko.state.driver.ConditionException;
import dev.cloudeko.state.driver.KeyRange;
import dev.cloudeko.state.driver.Store;
import dev.cloudeko.state.driver.StoreEntry;
import dev.cloudeko.state.sql.v1.EntryRow;
import io.vertx.core.Future;
import io.vertx.core.buffer.Buffer;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Keeps a key as its UTF-8 bytes, so keys sort by their bytes on every database. Each write holds its condition in its
 * statement, so it is atomic.
 */
final class SqlStore implements Store {

  private final Table<EntryRow> entries;
  private final String name;
  private final Filter store;

  SqlStore(Table<EntryRow> entries, String name) {
    this.entries = entries;
    this.name = name;
    this.store = eq("store", name);
  }

  @Override
  public Future<Optional<StoreEntry>> get(String key) {
    Timestamp now = Timestamps.fromMillis(Instant.now().toEpochMilli());
    Filter live = or(isNull("expire_time"), gt("expire_time", now));
    Filter filter = and(store, eq("key", ByteString.copyFromUtf8(key)), live);
    return entries.first(entries.query().where(filter)).map(row -> row.map(this::toStoreEntry));
  }

  @Override
  public Future<StoreEntry> set(StoreEntry entry, Condition condition) {
    String value = entry.json().toString(StandardCharsets.UTF_8);
    EntryRow.Builder row = EntryRow.newBuilder().setStore(name).setKey(ByteString.copyFromUtf8(entry.key()));
    row.setValue(value).setEtag(entry.etag());
    if (entry.expireTime() != null) {
      row.setExpireTime(Timestamps.fromMillis(entry.expireTime().toEpochMilli()));
    }
    Future<?> write = switch (condition) {
      case Condition.None _ -> entries.execute(List.of(row.build()), Conflict.merge());
      case Condition.Absent _ -> insert(row.build());
      case Condition.Matches(String etag) -> update(row.build(), etag);
    };
    return write.map(entry);
  }

  @Override
  public Future<Boolean> delete(String key, Condition condition) {
    Instant now = Instant.now();
    Filter row = and(store, eq("key", ByteString.copyFromUtf8(key)));
    Filter live = or(isNull("expire_time"), gt("expire_time", Timestamps.fromMillis(now.toEpochMilli())));
    return switch (condition) {
      case Condition.None _ -> {
        Future<List<EntryRow>> rows = entries.returning(entries.delete().where(row));
        yield rows.map(deleted -> deleted.stream().map(this::toStoreEntry).anyMatch(entry -> entry.isLive(now)));
      }
      case Condition.Absent _ -> {
        Future<Boolean> exists = entries.exists(entries.query().where(and(row, live)));
        yield exists.compose(isLive -> isLive
            ? Future.failedFuture(new ConditionException(key))
            : Future.succeededFuture(false));
      }
      case Condition.Matches(String etag) -> {
        Future<Long> count = entries.execute(entries.delete().where(and(row, eq("etag", etag), live)));
        yield count.compose(rows -> rows > 0
            ? Future.succeededFuture(true)
            : Future.failedFuture(new ConditionException(key)));
      }
    };
  }

  @Override
  public Future<List<StoreEntry>> list(KeyRange range, int limit) {
    Timestamp now = Timestamps.fromMillis(Instant.now().toEpochMilli());
    Filter live = or(isNull("expire_time"), gt("expire_time", now));
    Filter filter = and(inRange(range), live);
    Future<List<EntryRow>> rows = entries.list(entries.query().where(filter).orderBy("key").limit(limit));
    return rows.map(page -> page.stream().map(this::toStoreEntry).toList());
  }

  @Override
  public Future<Long> deleteAll(KeyRange range) {
    Timestamp now = Timestamps.fromMillis(Instant.now().toEpochMilli());
    Filter live = or(isNull("expire_time"), gt("expire_time", now));
    Future<Long> count = entries.execute(entries.delete().where(and(inRange(range), live)));
    Future<Long> deletion = count.compose(_ -> entries.execute(entries.delete().where(inRange(range))));
    return deletion.map(_ -> count.result());
  }

  private Future<EntryRow> insert(EntryRow row) {
    String key = row.getKey().toStringUtf8();
    Timestamp now = Timestamps.fromMillis(Instant.now().toEpochMilli());
    Filter pastExpiry = and(store, eq("key", row.getKey()), lte("expire_time", now));
    Future<Long> deletion = entries.execute(entries.delete().where(pastExpiry));
    Future<EntryRow> insert = deletion.compose(_ -> entries.insert(row));
    return insert.recover(failure -> Future.failedFuture(failure instanceof DuplicateKeyException
        ? new ConditionException(key)
        : failure));
  }

  private Future<Long> update(EntryRow row, String etag) {
    String key = row.getKey().toStringUtf8();
    Timestamp now = Timestamps.fromMillis(Instant.now().toEpochMilli());
    Filter live = or(isNull("expire_time"), gt("expire_time", now));
    Filter matching = and(store, eq("key", row.getKey()), eq("etag", etag), live);
    UpdateQuery update = entries.update().set("value", row.getValue()).set("etag", row.getEtag());
    update = row.hasExpireTime() ? update.set("expire_time", row.getExpireTime()) : update.unset("expire_time");
    Future<Long> count = entries.execute(update.where(matching));
    return count.compose(rows -> rows > 0
        ? Future.succeededFuture(rows)
        : Future.failedFuture(new ConditionException(key)));
  }

  private Filter inRange(KeyRange range) {
    String lowerBound = range.lowerBound();
    String upperBound = range.upperBound();
    Filter keys = lowerBound == null ? store : and(store, gt("key", ByteString.copyFromUtf8(lowerBound)));
    return upperBound == null ? keys : and(keys, lt("key", ByteString.copyFromUtf8(upperBound)));
  }

  private StoreEntry toStoreEntry(EntryRow row) {
    Instant expireTime = row.hasExpireTime() ? Instant.ofEpochMilli(Timestamps.toMillis(row.getExpireTime())) : null;
    return new StoreEntry(row.getKey().toStringUtf8(), Buffer.buffer(row.getValue()), row.getEtag(), expireTime);
  }
}
