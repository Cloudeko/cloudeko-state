package dev.cloudeko.state.sql.impl;

import io.vertx.core.Future;
import io.vertx.core.Vertx;
import io.vertx.sqlclient.Pool;
import io.vertx.sqlclient.Row;
import io.vertx.sqlclient.SqlConnection;
import io.vertx.sqlclient.SqlResult;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collector;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The tables of the service in one database, which it creates and upgrades itself as a backend opens. It runs the
 * migrations that the table {@code cloudeko_state_schema} does not list, in order, each in a transaction of its own
 * where the database has them, and records each version in that table. It holds the lock of the database while it
 * does, and checks each version again in its transaction, so two services that open one database at once apply each
 * migration once.
 */
final class SqlSchema {

  /**
   * The versions of the migrations, in order. Each is a folder of {@code src/main/migrations} of this module.
   */
  private static final List<String> VERSIONS = List.of("20261218134000");

  private final Vertx vertx;
  private final Pool pool;
  private final SqlDatabase database;

  SqlSchema(Vertx vertx, Pool pool, SqlDatabase database) {
    this.vertx = vertx;
    this.pool = pool;
    this.database = database;
  }

  /**
   * Applies the migrations that the database lacks.
   *
   * @return done once the database has every migration
   */
  public Future<Void> migrate() {
    return pool.withConnection(this::migrate);
  }

  /**
   * Applies the missing migrations while the connection holds the lock of the schema, and then frees the lock.
   */
  private Future<Void> migrate(SqlConnection connection) {
    Future<Void> migrations = query(connection, database.lock())
        .compose(_ -> query(connection, List.of(database.createSchemaTable())))
        .compose(_ -> versions(connection))
        .compose(versions -> migrateMissing(connection, versions));
    return migrations.eventually(() -> query(connection, database.unlock()));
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

  /**
   * Applies one migration in a transaction, unless another service applied it while this one waited for the lock.
   */
  private Future<Void> migrate(SqlConnection connection, String version) {
    Future<Void> migration = transaction(connection, database.begin())
        .compose(_ -> versions(connection))
        .compose(versions -> versions.contains(version) ? Future.succeededFuture() : writeMigration(connection, version))
        .compose(_ -> transaction(connection, "COMMIT"));
    return migration.recover(failure -> rollBack(connection, failure));
  }

  private Future<Void> rollBack(SqlConnection connection, Throwable failure) {
    return transaction(connection, "ROLLBACK").transform(_ -> Future.failedFuture(failure));
  }

  private Future<Void> writeMigration(SqlConnection connection, String version) {
    String insert = "INSERT INTO cloudeko_state_schema (version) VALUES ('" + version + "')";
    Future<List<String>> statements = vertx.executeBlocking(() -> statements(database.readMigration(version)));
    Future<Void> migration = statements.compose(script -> query(connection, script));
    return migration.compose(_ -> query(connection, List.of(insert)));
  }

  /**
   * Runs a statement of the transaction of a migration, on a database that has transactions of its schema.
   */
  private Future<Void> transaction(SqlConnection connection, String statement) {
    return database.begin() == null ? Future.succeededFuture() : query(connection, List.of(statement));
  }

  private Future<Set<String>> versions(SqlConnection connection) {
    Collector<Row, ?, Set<String>> versions = Collectors.mapping(row -> row.getString(0), Collectors.toSet());
    String select = "SELECT version FROM cloudeko_state_schema";
    return connection.query(select).collecting(versions).execute().map(SqlResult::value);
  }

  private Future<Void> query(SqlConnection connection, List<String> statements) {
    Future<Void> execution = Future.succeededFuture();
    for (String statement : statements) {
      execution = execution.compose(_ -> connection.query(statement).execute().mapEmpty());
    }
    return execution;
  }

  /**
   * Splits a migration script into its statements: they are separated by blank lines, and the comment lines and the
   * batch separators {@code GO} of the script are not statements.
   */
  private List<String> statements(String script) {
    Stream<String> lines = script.lines().filter(line -> !line.startsWith("--") && !line.strip().equals("GO"));
    String text = lines.collect(Collectors.joining("\n"));
    Stream<String> statements = Arrays.stream(text.split("\\n\\s*\\n")).map(String::strip);
    return statements.filter(statement -> !statement.isEmpty()).toList();
  }
}
