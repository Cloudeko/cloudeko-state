package dev.cloudeko.state.sql.impl;

import static dev.cloudeko.database.filter.Filter.and;

import com.google.protobuf.ByteString;
import com.google.protobuf.util.Timestamps;
import dev.cloudeko.data.DuplicateKeyException;
import dev.cloudeko.data.Table;
import dev.cloudeko.database.UpdateQuery;
import dev.cloudeko.database.filter.Filter;
import dev.cloudeko.state.driver.ConditionException;
import dev.cloudeko.state.driver.Page;
import dev.cloudeko.state.driver.Store;
import dev.cloudeko.state.driver.StoreEntry;
import dev.cloudeko.state.sql.v1.EntryRow;
import io.vertx.core.Future;
import io.vertx.core.buffer.Buffer;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * A {@link Store} as the rows of one store in the table {@code entries}, which {@link EntryFilters} select. A key is
 * kept as its UTF-8 bytes, so keys sort by their bytes on every database. The etag of an entry is its revision as text: a write raises it by one, and a new
 * row starts at a random revision, so a key that is deleted and written again does not get an etag it had before. A
 * condition is part of the statement that writes, so each write is atomic.
 */
final class SqlStore implements Store {

  private final Table<EntryRow> entries;
  private final String name;
  private final EntryFilters filters;
  private final SecureRandom random = new SecureRandom();

  SqlStore(Table<EntryRow> entries, String name) {
    this.entries = entries;
    this.name = name;
    this.filters = new EntryFilters(name);
  }

  @Override
  public Future<Optional<StoreEntry>> get(String key) {
    Filter filter = and(filters.key(key), filters.live(Instant.now()));
    return entries.first(entries.query().where(filter)).map(row -> row.map(this::toStoreEntry));
  }

  @Override
  public Future<StoreEntry> set(String key, Buffer json, Duration ttl) {
    EntryRow row = row(key, json, ttl, Instant.now());
    Future<Optional<EntryRow>> update = update(row, filters.key(key));
    return update.compose(match -> insertIfMissing(match, row, true)).map(this::toStoreEntry);
  }

  @Override
  public Future<StoreEntry> setIfAbsent(String key, Buffer json, Duration ttl) {
    Instant now = Instant.now();
    EntryRow row = row(key, json, ttl, now);
    Filter pastExpiry = and(filters.key(key), filters.pastExpiry(now));
    return update(row, pastExpiry).compose(match -> insertIfMissing(match, row, false)).map(this::toStoreEntry);
  }

  @Override
  public Future<StoreEntry> replace(String key, String etag, Buffer json, Duration ttl) {
    Instant now = Instant.now();
    Filter matching = and(filters.key(key), filters.etag(etag), filters.live(now));
    Future<Optional<EntryRow>> update = update(row(key, json, ttl, now), matching);
    return update.map(match -> toStoreEntry(match.orElseThrow(() -> new ConditionException(key))));
  }

  @Override
  public Future<Boolean> delete(String key) {
    Instant now = Instant.now();
    Future<List<EntryRow>> deletion = entries.returning(entries.delete().where(filters.key(key)));
    return deletion.map(rows -> rows.stream().map(this::toStoreEntry).anyMatch(entry -> entry.isLive(now)));
  }

  @Override
  public Future<Void> delete(String key, String etag) {
    Filter matching = and(filters.key(key), filters.etag(etag), filters.live(Instant.now()));
    return entries.execute(entries.delete().where(matching)).compose(count -> checkCondition(count > 0, key));
  }

  @Override
  public Future<Page> list(String prefix, int size, String lastKey) {
    Filter filter = and(filters.prefix(prefix), filters.live(Instant.now()));
    if (lastKey != null) {
      filter = and(filter, filters.after(lastKey));
    }
    Future<List<EntryRow>> rows = entries.list(entries.query().where(filter).orderBy("key").limit(size + 1L));
    return rows.map(page -> toPage(page, size));
  }

  @Override
  public Future<Long> deleteAll(String prefix) {
    Filter live = and(filters.prefix(prefix), filters.live(Instant.now()));
    Future<Long> count = entries.execute(entries.delete().where(live));
    Future<Long> deletion = count.compose(_ -> entries.execute(entries.delete().where(filters.prefix(prefix))));
    return deletion.map(_ -> count.result());
  }

  private EntryRow row(String key, Buffer json, Duration ttl, Instant now) {
    String value = json.toString(StandardCharsets.UTF_8);
    EntryRow.Builder row = EntryRow.newBuilder().setStore(name).setKey(ByteString.copyFromUtf8(key)).setValue(value);
    row.setRevision(random.nextLong(1, Long.MAX_VALUE / 2));
    if (ttl != null) {
      row.setExpireTime(Timestamps.fromMillis(now.plus(ttl).toEpochMilli()));
    }
    return row.build();
  }

  private Future<Optional<EntryRow>> update(EntryRow row, Filter filter) {
    UpdateQuery update = entries.update().set("value", row.getValue()).increment("revision", 1);
    update = row.hasExpireTime() ? update.set("expire_time", row.getExpireTime()) : update.unset("expire_time");
    return entries.returning(update.where(filter)).map(rows -> rows.stream().findFirst());
  }

  private Future<EntryRow> insertIfMissing(Optional<EntryRow> match, EntryRow row, boolean canUpdate) {
    return match.isPresent() ? Future.succeededFuture(match.get()) : insert(row, canUpdate);
  }

  /**
   * Inserts a new row. When another write inserts the key first, a write without condition updates that row, and a
   * write only of a missing key fails.
   */
  private Future<EntryRow> insert(EntryRow row, boolean canUpdate) {
    return entries.insert(row).recover(failure -> updateDuplicate(row, canUpdate, failure));
  }

  private Future<EntryRow> updateDuplicate(EntryRow row, boolean canUpdate, Throwable failure) {
    String key = row.getKey().toStringUtf8();
    if (!(failure instanceof DuplicateKeyException)) {
      return Future.failedFuture(failure);
    }
    if (!canUpdate) {
      return Future.failedFuture(new ConditionException(key));
    }
    return update(row, filters.key(key)).compose(match -> insertIfMissing(match, row, false));
  }

  private Future<Void> checkCondition(boolean holds, String key) {
    return holds ? Future.succeededFuture() : Future.failedFuture(new ConditionException(key));
  }

  private Page toPage(List<EntryRow> rows, int size) {
    List<StoreEntry> page = rows.stream().limit(size).map(this::toStoreEntry).toList();
    return new Page(page, rows.size() > size);
  }

  private StoreEntry toStoreEntry(EntryRow row) {
    String etag = Long.toString(row.getRevision());
    Instant expireTime = row.hasExpireTime() ? Instant.ofEpochMilli(Timestamps.toMillis(row.getExpireTime())) : null;
    return new StoreEntry(row.getKey().toStringUtf8(), Buffer.buffer(row.getValue()), etag, expireTime);
  }
}
