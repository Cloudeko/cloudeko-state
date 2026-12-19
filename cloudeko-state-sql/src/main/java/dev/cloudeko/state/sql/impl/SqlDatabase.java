package dev.cloudeko.state.sql.impl;

import dev.cloudeko.data.mariadb.MariaDbDriver;
import dev.cloudeko.data.postgres.PostgresDriver;
import dev.cloudeko.data.sqlite.SqliteDriver;
import dev.cloudeko.data.sqlserver.SqlServerDriver;
import dev.cloudeko.state.driver.Credentials;
import io.vertx.core.Vertx;
import io.vertx.jdbcclient.JDBCConnectOptions;
import io.vertx.jdbcclient.JDBCPool;
import io.vertx.sqlclient.DatabaseException;
import io.vertx.sqlclient.Pool;
import io.vertx.sqlclient.PoolOptions;
import io.vertx.sqlclient.SqlConnectOptions;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

/**
 * What differs between the SQL databases. Every database but SQLite is a server, which the universal SQL client opens
 * from its URL. SQLite is a file in the data folder, which the JDBC client opens. MariaDB's URL asks for the rows that
 * a statement changes instead of the rows it matches, as the data access needs.
 */
public enum SqlDatabase {

  POSTGRESQL("postgresql", 5432, null, PostgresDriver::new,
      List.of("SELECT pg_advisory_lock(hashtext('cloudeko_state_schema'))"),
      List.of("SELECT pg_advisory_unlock(hashtext('cloudeko_state_schema'))"),
      "CREATE TABLE IF NOT EXISTS cloudeko_state_schema (version VARCHAR(14) PRIMARY KEY)", "BEGIN",
      Set.of("28000", "28P01"), Set.of()),

  MARIADB("mariadb", 3306, "useAffectedRows=true", MariaDbDriver::new,
      List.of("SELECT GET_LOCK('cloudeko_state_schema', 60)"),
      List.of("SELECT RELEASE_LOCK('cloudeko_state_schema')"),
      "CREATE TABLE IF NOT EXISTS cloudeko_state_schema (version VARCHAR(14) PRIMARY KEY)", null, Set.of(),
      Set.of(1045)),

  SQLSERVER("sqlserver", 1433, null, SqlServerDriver::new,
      List.of("EXEC sp_getapplock @Resource = 'cloudeko_state_schema', @LockMode = 'Exclusive',"
          + " @LockOwner = 'Session', @LockTimeout = 60000"),
      List.of("EXEC sp_releaseapplock @Resource = 'cloudeko_state_schema', @LockOwner = 'Session'"),
      "IF OBJECT_ID(N'cloudeko_state_schema', N'U') IS NULL"
          + " CREATE TABLE cloudeko_state_schema (version VARCHAR(14) PRIMARY KEY)",
      "BEGIN TRANSACTION", Set.of(), Set.of(18456)),

  SQLITE("sqlite", 0, null, SqliteDriver::new, List.of(), List.of(),
      "CREATE TABLE IF NOT EXISTS cloudeko_state_schema (version TEXT PRIMARY KEY)", "BEGIN IMMEDIATE", Set.of(),
      Set.of()) {

    @Override
    public Pool createPool(Vertx vertx, String url, Credentials credentials, PoolOptions options) {
      return JDBCPool.pool(vertx, new JDBCConnectOptions().setJdbcUrl("jdbc:" + url), options);
    }
  };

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

  public String scheme() {
    return scheme;
  }

  public int defaultPort() {
    return defaultPort;
  }

  public Pool createPool(Vertx vertx, String url, Credentials credentials, PoolOptions options) {
    String connectionUrl = urlAttributes == null ? url : url + (url.contains("?") ? "&" : "?") + urlAttributes;
    SqlConnectOptions connectOptions = SqlConnectOptions.fromUri(connectionUrl).setUser(credentials.username());
    if (credentials.password() != null) {
      connectOptions.setPassword(credentials.password());
    }
    return Pool.pool(vertx, connectOptions, options);
  }

  public dev.cloudeko.data.Driver dataDriver() {
    return dataDriver.get();
  }

  /**
   * Returns the statements that take the migrations' lock on a connection, waiting while another service holds it.
   * SQLite has none: its {@link #begin()} takes the lock.
   *
   * @return the statements
   */
  public List<String> lock() {
    return lock;
  }

  public List<String> unlock() {
    return unlock;
  }

  public String createSchemaTable() {
    return createSchemaTable;
  }

  /**
   * Returns the statement that starts a migration's transaction.
   *
   * @return the statement, or {@code null} for MariaDB, whose statements that change a table commit by themselves
   */
  public String begin() {
    return begin;
  }

  public boolean isCredentialsRefused(Throwable failure) {
    if (!(failure instanceof DatabaseException database)) {
      return false;
    }
    return credentialSqlStates.contains(database.getSqlState()) || credentialErrorCodes.contains(database.getErrorCode());
  }
}
