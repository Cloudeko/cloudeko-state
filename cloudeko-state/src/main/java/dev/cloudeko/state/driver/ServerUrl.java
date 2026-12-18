package dev.cloudeko.state.driver;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Stream;

/**
 * The URL of a server, such as {@code postgresql://db.example.com/orders}, checked and in its normal form: the scheme
 * and the host in lower case, and the default port filled in. A URL with a user or a password, in front of the host or
 * as a {@code user} or {@code password} parameter, is refused, so that a URL can be shown. A message about a URL that
 * is refused never holds the URL, which may hold a password.
 */
public final class ServerUrl {

  private final URI uri;

  /**
   * Checks a URL.
   *
   * @param field the field of the URL, such as {@code sql.url}, which the messages name
   * @param url the URL
   * @param defaultPort the port of the server when the URL has none
   * @throws IllegalArgumentException when the URL is empty, is not a URL with a host, or holds a user or a password
   */
  public ServerUrl(String field, String url, int defaultPort) {
    if (url.isEmpty()) {
      throw new IllegalArgumentException("Field '" + field + "' is missing.");
    }
    URI uri;
    try {
      uri = new URI(url);
    } catch (URISyntaxException failure) {
      throw new IllegalArgumentException("Field '" + field + "' is not a URL.");
    }
    if (uri.getRawUserInfo() != null || hasCredentialParameter(uri.getRawQuery())) {
      String message = "Field '" + field + "' must not hold a user or a password: set them in 'username' and 'password'.";
      throw new IllegalArgumentException(message);
    }
    if (uri.getScheme() == null || uri.getHost() == null) {
      throw new IllegalArgumentException("Field '" + field + "' must be a URL with a host, not '" + url + "'.");
    }
    String scheme = uri.getScheme().toLowerCase(Locale.ROOT);
    String host = uri.getHost().toLowerCase(Locale.ROOT);
    int port = uri.getPort() == -1 ? defaultPort : uri.getPort();
    try {
      this.uri = new URI(scheme, null, host, port, uri.getPath(), uri.getQuery(), null);
    } catch (URISyntaxException failure) {
      throw new IllegalArgumentException("Field '" + field + "' is not a URL.");
    }
  }

  /**
   * @return the scheme, in lower case
   */
  public String getScheme() {
    return uri.getScheme();
  }

  /**
   * @return the URL in its normal form
   */
  @Override
  public String toString() {
    return uri.toString();
  }

  private boolean hasCredentialParameter(String query) {
    if (query == null) {
      return false;
    }
    Stream<String> names = Arrays.stream(query.split("&")).map(parameter -> parameter.split("=", 2)[0]);
    Set<String> credentialNames = Set.of("user", "password");
    return names.map(name -> name.toLowerCase(Locale.ROOT)).anyMatch(credentialNames::contains);
  }
}
