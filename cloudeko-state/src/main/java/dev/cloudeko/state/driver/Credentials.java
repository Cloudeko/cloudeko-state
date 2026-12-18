package dev.cloudeko.state.driver;

/**
 * The username and the password of a backend, as a {@code Connect} gives them. An empty text of the request is
 * {@code null}: a value nobody gave. {@link #toString()} never shows the password.
 *
 * @param username the user, or {@code null}
 * @param password the password, or {@code null}
 */
public record Credentials(String username, String password) {

  public Credentials {
    username = username == null || username.isEmpty() ? null : username;
    password = password == null || password.isEmpty() ? null : password;
  }

  /**
   * @return {@code true} when neither a username nor a password is given
   */
  public boolean isEmpty() {
    return username == null && password == null;
  }

  @Override
  public String toString() {
    return "Credentials[username=" + username + "]";
  }
}
