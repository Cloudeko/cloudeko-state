package dev.cloudeko.state.sql;

import dev.cloudeko.state.api.v1.ConnectRequest;
import dev.cloudeko.state.driver.BackendSpecification;
import dev.cloudeko.state.driver.Credentials;
import dev.cloudeko.state.driver.ServerDriver;
import dev.cloudeko.state.sql.impl.SqlDatabase;
import dev.cloudeko.state.sql.impl.SqlSpecification;
import java.net.URI;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The {@code sql} driver: PostgreSQL at {@code postgresql://}, MariaDB at {@code mariadb://}, SQL Server at
 * {@code sqlserver://}, and SQLite at {@code sqlite:<PATH>}.
 *
 * <p>
 * A URL of another scheme fails {@link #readSpecification} with an {@link IllegalArgumentException} that lists the
 * schemes. A server URL without a port gets its database's port, and needs a username. A SQLite URL names a file
 * relative to the data folder, which it must stay in, and takes no username and no password. SQLite creates a missing
 * file, but not its folder.
 *
 * <p>
 * Each backend has one pool of at most 8 connections. The driver runs the migrations that the database lacks before the
 * backend opens.
 */
public final class SqlDriver extends ServerDriver {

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
    String lowerScheme = scheme.toLowerCase(Locale.ROOT);
    Stream<SqlDatabase> databases = Arrays.stream(SqlDatabase.values());
    Optional<SqlDatabase> match = databases.filter(candidate -> candidate.scheme().equals(lowerScheme)).findFirst();
    SqlDatabase database = match.orElseThrow(() -> {
      Stream<String> schemes = Arrays.stream(SqlDatabase.values()).map(known -> "'" + known.scheme() + "'");
      String list = schemes.collect(Collectors.joining(", "));
      return new IllegalArgumentException("Field 'sql.url' has scheme '" + scheme + "', which is not one of " + list
          + ".");
    });
    Credentials credentials = new Credentials(request.getSql().getUsername(), request.getSql().getPassword());
    if (database == SqlDatabase.SQLITE) {
      return readSqliteFile(url, credentials, dataDirectory);
    }
    URI serverUrl = readServerUrl("sql.url", url, database.defaultPort());
    if (credentials.username() == null) {
      throw new IllegalArgumentException("Field 'sql.username' is missing.");
    }
    return new SqlSpecification(database, serverUrl.toString(), credentials);
  }

  private SqlSpecification readSqliteFile(String url, Credentials credentials, Path dataDirectory) {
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
