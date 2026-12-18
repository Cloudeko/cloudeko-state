package dev.cloudeko.state.sql;

import dev.cloudeko.state.api.v1.ConnectRequest;
import dev.cloudeko.state.driver.BackendSpecification;
import dev.cloudeko.state.driver.Credentials;
import dev.cloudeko.state.driver.Driver;
import dev.cloudeko.state.driver.ServerUrl;
import dev.cloudeko.state.sql.impl.SqlDatabase;
import dev.cloudeko.state.sql.impl.SqlSpecification;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The driver of SQL databases, named {@code sql}: PostgreSQL at {@code postgresql://}, MariaDB at {@code mariadb://},
 * SQL Server at {@code sqlserver://}, and SQLite at {@code sqlite:<PATH>}.
 *
 * <p>
 * A URL of another scheme fails {@link #readSpecification} with an {@link IllegalArgumentException} that lists the
 * schemes. A server URL has the port of its database when it names none, and needs a username. Its normal form has
 * the scheme and the host in lower case. A SQLite URL names a file by a path relative to the data folder, which must
 * stay in it, and takes no username and no password. Its normal form has the absolute path. SQLite creates the file
 * when it is missing, but not its folder.
 *
 * <p>
 * Each backend has one pool of at most 8 connections. The driver applies the migrations that the database lacks
 * before the backend answers, and keeps the entries in the table {@code entries}.
 */
public final class SqlDriver implements Driver {

  private static final String SQLITE_PREFIX = "sqlite:";

  @Override
  public String getName() {
    return "sql";
  }

  @Override
  public BackendSpecification readSpecification(ConnectRequest request, Path dataDirectory) {
    String url = request.getSql().getUrl();
    if (url.isEmpty()) {
      throw new IllegalArgumentException("Field 'sql.url' is missing.");
    }
    String scheme = url.substring(0, Math.max(url.indexOf(':'), 0));
    SqlDatabase database = databaseOf(scheme);
    Credentials credentials = new Credentials(request.getSql().getUsername(), request.getSql().getPassword());
    if (database == SqlDatabase.SQLITE) {
      return readFile(url, credentials, dataDirectory);
    }
    ServerUrl serverUrl = new ServerUrl("sql.url", url, database.defaultPort());
    if (credentials.username() == null) {
      throw new IllegalArgumentException("Field 'sql.username' is missing.");
    }
    return new SqlSpecification(database, serverUrl.toString(), credentials);
  }

  private SqlDatabase databaseOf(String scheme) {
    for (SqlDatabase database : SqlDatabase.values()) {
      if (database.scheme().equals(scheme.toLowerCase(Locale.ROOT))) {
        return database;
      }
    }
    Stream<String> schemes = Arrays.stream(SqlDatabase.values()).map(database -> "'" + database.scheme() + "'");
    String list = schemes.collect(Collectors.joining(", "));
    throw new IllegalArgumentException("Field 'sql.url' has scheme '" + scheme + "', which is not one of " + list + ".");
  }

  private SqlSpecification readFile(String url, Credentials credentials, Path dataDirectory) {
    if (!credentials.isEmpty()) {
      String message = "Fields 'sql.username' and 'sql.password' must not be set for a 'sqlite:' URL.";
      throw new IllegalArgumentException(message);
    }
    String path = url.substring(SQLITE_PREFIX.length());
    Path file = path.isEmpty() ? dataDirectory : dataDirectory.resolve(path).normalize();
    if (!file.startsWith(dataDirectory) || file.equals(dataDirectory)) {
      String message = "Field 'sql.url' must name a file in the data folder, as 'sqlite:<PATH>', not '" + url + "'.";
      throw new IllegalArgumentException(message);
    }
    return new SqlSpecification(SqlDatabase.SQLITE, SQLITE_PREFIX + file, credentials);
  }
}
