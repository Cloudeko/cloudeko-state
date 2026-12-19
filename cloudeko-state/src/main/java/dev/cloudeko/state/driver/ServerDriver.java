package dev.cloudeko.state.driver;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;

/**
 * A {@link Driver} of servers at URLs, such as {@code redis://localhost:6379/0}. It refuses a URL with a user or a
 * password, in front of the host or as a {@code user} or {@code password} parameter, so that a URL can be shown. A
 * message about a text that is not a URL never holds the text, which may hold a password.
 */
public abstract class ServerDriver implements Driver {

  private static final Set<String> CREDENTIAL_PARAMETERS = Set.of("user", "password");

  /**
   * Reads a server's URL in normal form: the scheme and the host in lower case, and the default port filled in.
   *
   * @param field the URL's field, such as {@code sql.url}, which the messages name
   * @param url the URL
   * @param defaultPort the server's port when the URL has none
   * @return the URL in normal form
   * @throws IllegalArgumentException when the URL is empty, is not a URL with a host, or holds a user or a password
   */
  protected URI readServerUrl(String field, String url, int defaultPort) {
    if (url.isEmpty()) {
      throw new IllegalArgumentException("Field '" + field + "' is missing.");
    }
    try {
      URI uri = new URI(url);
      String query = uri.getRawQuery();
      boolean hasCredentialParameter = query != null && Arrays.stream(query.split("&")).map(parameter -> parameter
          .split("=", 2)[0].toLowerCase(Locale.ROOT)).anyMatch(CREDENTIAL_PARAMETERS::contains);
      if (uri.getRawUserInfo() != null || hasCredentialParameter) {
        String rule = "must not hold a user or a password: set them in 'username' and 'password'";
        throw new IllegalArgumentException("Field '" + field + "' " + rule + ".");
      }
      if (uri.getScheme() == null || uri.getHost() == null) {
        throw new IllegalArgumentException("Field '" + field + "' must be a URL with a host, not '" + url + "'.");
      }
      String scheme = uri.getScheme().toLowerCase(Locale.ROOT);
      String host = uri.getHost().toLowerCase(Locale.ROOT);
      int port = uri.getPort() == -1 ? defaultPort : uri.getPort();
      return new URI(scheme, null, host, port, uri.getPath(), uri.getQuery(), null);
    } catch (URISyntaxException failure) {
      throw new IllegalArgumentException("Field '" + field + "' is not a URL.");
    }
  }
}
