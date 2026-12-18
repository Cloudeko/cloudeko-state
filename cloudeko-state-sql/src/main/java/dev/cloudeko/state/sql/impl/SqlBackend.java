package dev.cloudeko.state.sql.impl;

import static dev.cloudeko.database.filter.Filter.lte;

import com.google.protobuf.util.Timestamps;
import dev.cloudeko.data.Database;
import dev.cloudeko.data.Table;
import dev.cloudeko.data.protobuf.ProtobufExtension;
import dev.cloudeko.database.filter.Filter;
import dev.cloudeko.state.driver.Backend;
import dev.cloudeko.state.driver.Store;
import dev.cloudeko.state.sql.v1.EntryRow;
import io.vertx.core.Future;
import io.vertx.core.Vertx;
import io.vertx.sqlclient.Pool;
import java.lang.System.Logger.Level;
import java.time.Instant;

/**
 * A {@link Backend} over one pool of a SQL database, whose stores share the table {@code entries}. Every minute, it
 * deletes the entries past their expiry, which no store returns in the meantime.
 */
final class SqlBackend implements Backend {

  private static final System.Logger LOGGER = System.getLogger(SqlBackend.class.getName());
  private static final long EXPIRY_INTERVAL = 60_000;

  private final Vertx vertx;
  private final Pool pool;
  private final Table<EntryRow> entries;
  private final long expiryTimer;

  SqlBackend(Vertx vertx, Pool pool, dev.cloudeko.data.Driver driver) {
    this.vertx = vertx;
    this.pool = pool;
    Database database = Database.builder(pool, driver).extension(new ProtobufExtension()).build();
    this.entries = database.table(EntryRow.getDefaultInstance());
    this.expiryTimer = vertx.setPeriodic(EXPIRY_INTERVAL, _ -> deleteEntriesPastExpiry());
  }

  private void deleteEntriesPastExpiry() {
    Filter pastExpiry = lte("expire_time", Timestamps.fromMillis(Instant.now().toEpochMilli()));
    Future<?> deletion = entries.execute(entries.delete().where(pastExpiry));
    deletion.onFailure(failure -> LOGGER.log(Level.WARNING, "Entries past their expiry cannot be deleted.", failure));
  }

  @Override
  public Store store(String name) {
    return new SqlStore(entries, name);
  }

  @Override
  public Future<Void> close() {
    vertx.cancelTimer(expiryTimer);
    return pool.close();
  }
}
