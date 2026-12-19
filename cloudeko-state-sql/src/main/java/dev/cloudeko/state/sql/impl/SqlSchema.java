package dev.cloudeko.state.sql.impl;

import io.vertx.core.Future;
import io.vertx.core.Vertx;
import io.vertx.sqlclient.Pool;
import io.vertx.sqlclient.Row;
import io.vertx.sqlclient.SqlConnection;
import io.vertx.sqlclient.SqlResult;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collector;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Creates and upgrades the service's tables when a backend opens. Under the database's lock, it runs each migration
 * that {@code cloudeko_state_schema} lacks in its own transaction, and checks the version again inside it, so two
 * services that open one database at once run each migration once. A migration's script is the resource
 * {@code /dev/cloudeko/state/sql/migrations/<VERSION>/<DATABASE>/V<VERSION>.sql}. Blank lines separate its statements,
 * and it skips comment lines and {@code GO}.
 */
final class SqlSchema {

  private static final List<String> VERSIONS = List.of("20261218134000");
  private static final String SELECT_VERSIONS = "SELECT version FROM cloudeko_state_schema";
  private static final List<String> COMMIT = List.of("COMMIT");
  private static final List<String> ROLLBACK = List.of("ROLLBACK");

  private final Vertx vertx;
  private final Pool pool;
  private final SqlDatabase database;

  SqlSchema(Vertx vertx, Pool pool, SqlDatabase database) {
    this.vertx = vertx;
    this.pool = pool;
    this.database = database;
  }

  public Future<Void> migrate() {
    return pool.withConnection(this::migrate);
  }

  private Future<Void> migrate(SqlConnection connection) {
    Future<Void> lock = execute(connection, database.lock());
    Future<Void> schemaTable = lock.compose(_ -> execute(connection, List.of(database.createSchemaTable())));
    Future<Set<String>> versions = schemaTable.compose(_ -> readVersions(connection));
    Future<Void> migrations = versions.compose(databaseVersions -> migrateMissing(connection, databaseVersions));
    return migrations.eventually(() -> execute(connection, database.unlock()));
  }

  private Future<Void> migrateMissing(SqlConnection connection, Set<String> versions) {
    Future<Void> migrations = Future.succeededFuture();
    for (String version : VERSIONS) {
      if (!versions.contains(version)) {
        migrations = migrations.compose(_ -> migrate(connection, version));
      }
    }
    return migrations;
  }

  private Future<Void> migrate(SqlConnection connection, String version) {
    boolean hasTransaction = database.begin() != null;
    Future<Void> transaction = execute(connection, hasTransaction ? List.of(database.begin()) : List.of());
    Future<Set<String>> versions = transaction.compose(_ -> readVersions(connection));
    Future<Void> migration = versions.compose(databaseVersions -> databaseVersions.contains(version)
        ? Future.succeededFuture()
        : writeMigration(connection, version));
    Future<Void> commit = migration.compose(_ -> execute(connection, hasTransaction ? COMMIT : List.of()));
    Future<Void> rollback = commit.recover(_ -> execute(connection, hasTransaction ? ROLLBACK : List.of()));
    return rollback.transform(_ -> commit);
  }

  private Future<Void> writeMigration(SqlConnection connection, String version) {
    String insert = "INSERT INTO cloudeko_state_schema (version) VALUES ('" + version + "')";
    Future<String> script = vertx.executeBlocking(() -> readMigration(version));
    Future<List<String>> statements = script.map(text -> {
      Stream<String> lines = text.lines().filter(line -> !line.startsWith("--") && !line.strip().equals("GO"));
      String body = lines.collect(Collectors.joining("\n"));
      Stream<String> parts = Arrays.stream(body.split("\\n\\s*\\n")).map(String::strip);
      return parts.filter(statement -> !statement.isEmpty()).toList();
    });
    Future<Void> migration = statements.compose(scriptStatements -> execute(connection, scriptStatements));
    return migration.compose(_ -> execute(connection, List.of(insert)));
  }

  private Future<Set<String>> readVersions(SqlConnection connection) {
    Collector<Row, ?, Set<String>> versions = Collectors.mapping(row -> row.getString(0), Collectors.toSet());
    return connection.query(SELECT_VERSIONS).collecting(versions).execute().map(SqlResult::value);
  }

  private Future<Void> execute(SqlConnection connection, List<String> statements) {
    Future<Void> execution = Future.succeededFuture();
    for (String statement : statements) {
      execution = execution.compose(_ -> connection.query(statement).execute().mapEmpty());
    }
    return execution;
  }

  private String readMigration(String version) {
    String folder = database.name().toLowerCase(Locale.ROOT);
    String file = "/dev/cloudeko/state/sql/migrations/" + version + "/" + folder + "/V" + version + ".sql";
    try (InputStream resource = SqlSchema.class.getResourceAsStream(file)) {
      if (resource == null) {
        throw new IllegalStateException("Migration '" + file + "' is missing.");
      }
      return new String(resource.readAllBytes(), StandardCharsets.UTF_8);
    } catch (IOException failure) {
      throw new UncheckedIOException("Migration '" + file + "' cannot be read.", failure);
    }
  }
}
