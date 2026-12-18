package dev.cloudeko.state.sql.impl;

import dev.cloudeko.data.mariadb.MariaDbDriver;
import dev.cloudeko.data.postgres.PostgresDriver;
import dev.cloudeko.data.sqlite.SqliteDriver;
import dev.cloudeko.data.sqlserver.SqlServerDriver;
import io.vertx.sqlclient.DatabaseException;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

/**
 * The databases that the SQL driver opens, and what differs between them: the schemes of their URLs, their port when
 * a URL has none, the attributes their connection URL needs, the folder of their migrations, how a migration takes its
 * lock and its transaction, and the errors with which they refuse credentials. Every database but SQLite is a server,
 * which the universal SQL client opens from its URL. SQLite is a file in the data folder, which the JDBC client opens.
 */
public enum SqlDatabase {

  /**
   * PostgreSQL, at {@code postgresql://}.
   */
  POSTGRESQL("postgresql", 5432, null, PostgresDriver::new,
      List.of("SELECT pg_advisory_lock(hashtext('cloudeko_state_schema'))"),
      List.of("SELECT pg_advisory_unlock(hashtext('cloudeko_state_schema'))"),
      "CREATE TABLE IF NOT EXISTS cloudeko_state_schema (version VARCHAR(14) PRIMARY KEY)", "BEGIN",
      Set.of("28000", "28P01"), Set.of()),

  /**
   * MariaDB, at {@code mariadb://}. Its connections count the rows that a statement changes, not the rows it matches,
   * which the data access needs. A statement that changes a table commits by itself, so a migration has no
   * transaction.
   */
  MARIADB("mariadb", 3306, "useAffectedRows=true", MariaDbDriver::new,
      List.of("SELECT GET_LOCK('cloudeko_state_schema', 60)"),
      List.of("SELECT RELEASE_LOCK('cloudeko_state_schema')"),
      "CREATE TABLE IF NOT EXISTS cloudeko_state_schema (version VARCHAR(14) PRIMARY KEY)", null, Set.of(),
      Set.of(1045)),

  /**
   * SQL Server, at {@code sqlserver://}.
   */
  SQLSERVER("sqlserver", 1433, null, SqlServerDriver::new,
      List.of("EXEC sp_getapplock @Resource = 'cloudeko_state_schema', @LockMode = 'Exclusive',"
          + " @LockOwner = 'Session', @LockTimeout = 60000"),
      List.of("EXEC sp_releaseapplock @Resource = 'cloudeko_state_schema', @LockOwner = 'Session'"),
      "IF OBJECT_ID(N'cloudeko_state_schema', N'U') IS NULL"
          + " CREATE TABLE cloudeko_state_schema (version VARCHAR(14) PRIMARY KEY)",
      "BEGIN TRANSACTION", Set.of(), Set.of(18456)),

  /**
   * SQLite, at {@code sqlite:<PATH>}. Its migration takes the lock of the whole file with its transaction.
   */
  SQLITE("sqlite", 0, null, SqliteDriver::new, List.of(), List.of(),
      "CREATE TABLE IF NOT EXISTS cloudeko_state_schema (version TEXT PRIMARY KEY)", "BEGIN IMMEDIATE", Set.of(),
      Set.of());

  private final String scheme;
  private final int defaultPort;
  private final String urlAttributes;
  private final Supplier<dev.cloudeko.data.Driver> dataDriver;
  private final List<String> lock;
  private final List<String> unlock;
  private final String createSchemaTable;
  private final String begin;
  private final Set<String> credentialSqlStates;
  private final Set<Integer> credentialErrorCodes;

  SqlDatabase(String scheme, int defaultPort, String urlAttributes, Supplier<dev.cloudeko.data.Driver> dataDriver,
      List<String> lock, List<String> unlock, String createSchemaTable, String begin, Set<String> credentialSqlStates,
      Set<Integer> credentialErrorCodes) {
    this.scheme = scheme;
    this.defaultPort = defaultPort;
    this.urlAttributes = urlAttributes;
    this.dataDriver = dataDriver;
    this.lock = lock;
    this.unlock = unlock;
    this.createSchemaTable = createSchemaTable;
    this.begin = begin;
    this.credentialSqlStates = credentialSqlStates;
    this.credentialErrorCodes = credentialErrorCodes;
  }

  /**
   * @return the scheme of the URLs of the database, in lower case
   */
  public String scheme() {
    return scheme;
  }

  /**
   * @return the port of a URL that names none, or {@code 0} for SQLite, whose URLs have no port
   */
  public int defaultPort() {
    return defaultPort;
  }

  /**
   * Returns the URL with which the client connects to a URL in its normal form: the URL with the attributes that the
   * database needs.
   *
   * @param url a URL in its normal form
   * @return the URL to connect to
   */
  public String connectionUrl(String url) {
    return urlAttributes == null ? url : url + (url.contains("?") ? "&" : "?") + urlAttributes;
  }

  /**
   * @return a new driver of the database for the data access
   */
  public dev.cloudeko.data.Driver dataDriver() {
    return dataDriver.get();
  }

  /**
   * @return the statements that take the lock of the migrations on a connection, waiting for a service that holds
   * it, or none when {@link #begin()} takes it
   */
  public List<String> lock() {
    return lock;
  }

  /**
   * @return the statements that release the lock that {@link #lock()} took
   */
  public List<String> unlock() {
    return unlock;
  }

  /**
   * @return the statement that creates the table {@code cloudeko_state_schema}, with the column {@code version}, when
   * it is missing
   */
  public String createSchemaTable() {
    return createSchemaTable;
  }

  /**
   * @return the statement that starts the transaction of one migration, or {@code null} when the statements of a
   * migration commit by themselves
   */
  public String begin() {
    return begin;
  }

  /**
   * @param failure a failure to open a backend of the database
   * @return {@code true} when the database refused the username or the password
   */
  public boolean isCredentialsRefused(Throwable failure) {
    if (!(failure instanceof DatabaseException database)) {
      return false;
    }
    return credentialSqlStates.contains(database.getSqlState()) || credentialErrorCodes.contains(database.getErrorCode());
  }

  /**
   * Reads the script of a migration of the database. It blocks.
   *
   * @param version the version of the migration, a folder of {@code src/main/migrations}
   * @return the script
   */
  public String readMigration(String version) {
    String folder = name().toLowerCase(java.util.Locale.ROOT);
    String file = "/dev/cloudeko/state/sql/migrations/" + version + "/" + folder + "/V" + version + ".sql";
    try (InputStream resource = SqlDatabase.class.getResourceAsStream(file)) {
      if (resource == null) {
        throw new IllegalStateException("Migration '" + file + "' is missing.");
      }
      return new String(resource.readAllBytes(), StandardCharsets.UTF_8);
    } catch (IOException failure) {
      throw new UncheckedIOException("Migration '" + file + "' cannot be read.", failure);
    }
  }
}
