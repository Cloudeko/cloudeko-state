package dev.cloudeko.state.connection;

import io.vertx.grpc.common.GrpcStatus;
import io.vertx.grpc.server.StatusException;
import java.nio.charset.StandardCharsets;

/**
 * The key of an entry: 1 to 1024 bytes of non-empty segments separated by {@code /}, such as {@code anne/7}.
 *
 * @param key the key
 */
public record EntryKey(String key) {

  /**
   * The most bytes of a key, in UTF-8.
   */
  public static final int MAX_LENGTH = 1024;

  /**
   * @throws StatusException with {@code INVALID_ARGUMENT} when the key is not a key
   */
  public EntryKey {
    int length = key.getBytes(StandardCharsets.UTF_8).length;
    if (length == 0 || length > MAX_LENGTH || key.startsWith("/") || key.endsWith("/") || key.contains("//")) {
      String message = "Field 'key' must be 1 to 1024 bytes of non-empty segments separated by '/', not '" + key + "'.";
      throw new StatusException(GrpcStatus.INVALID_ARGUMENT, message);
    }
  }
}
