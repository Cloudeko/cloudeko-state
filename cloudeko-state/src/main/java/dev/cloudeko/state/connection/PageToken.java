package dev.cloudeko.state.connection;

import io.vertx.grpc.common.GrpcStatus;
import io.vertx.grpc.server.StatusException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * Where a page starts: after the last key of the page before, as base64url. The token is not secret: it is the key.
 *
 * @param lastKey the last key of the page before, or {@code null} for the first page
 */
public record PageToken(String lastKey) {

  /**
   * Reads the token of a request.
   *
   * @param token the token, or empty for the first page
   * @param prefix the prefix of the request, which the key of the token must start with
   * @throws StatusException with {@code INVALID_ARGUMENT} when the token is not a token of the prefix
   */
  public PageToken(String token, KeyPrefix prefix) {
    String key = null;
    boolean isToken = token.isEmpty();
    if (!token.isEmpty()) {
      try {
        key = new EntryKey(new String(Base64.getUrlDecoder().decode(token), StandardCharsets.UTF_8)).key();
        isToken = key.startsWith(prefix.prefix());
      } catch (IllegalArgumentException | StatusException failure) {
        isToken = false;
      }
    }
    if (!isToken) {
      String message = "Field 'page_token' is not a token of a page of prefix '" + prefix.prefix() + "'.";
      throw new StatusException(GrpcStatus.INVALID_ARGUMENT, message);
    }
    this(key);
  }

  /**
   * @return the token of the page after the key, never empty
   */
  public String encode() {
    return Base64.getUrlEncoder().withoutPadding().encodeToString(lastKey.getBytes(StandardCharsets.UTF_8));
  }
}
