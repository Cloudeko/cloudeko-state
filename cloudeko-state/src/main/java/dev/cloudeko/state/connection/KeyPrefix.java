package dev.cloudeko.state.connection;

import io.vertx.grpc.common.GrpcStatus;
import io.vertx.grpc.server.StatusException;
import java.nio.charset.StandardCharsets;

/**
 * A prefix of keys: empty, or one or more non-empty segments followed by {@code /}, such as {@code anne/}. It matches
 * whole segments: {@code anne/} matches {@code anne/7}, and not {@code annex/7}.
 *
 * @param prefix the prefix
 */
public record KeyPrefix(String prefix) {

  /**
   * @throws StatusException with {@code INVALID_ARGUMENT} when the prefix is not a prefix
   */
  public KeyPrefix {
    boolean isShort = prefix.getBytes(StandardCharsets.UTF_8).length <= EntryKey.MAX_LENGTH;
    boolean isSegments = prefix.endsWith("/") && !prefix.startsWith("/") && !prefix.contains("//");
    if (!prefix.isEmpty() && !(isShort && isSegments)) {
      String message = "Field 'prefix' must be empty, or non-empty segments each followed by '/', not '" + prefix + "'.";
      throw new StatusException(GrpcStatus.INVALID_ARGUMENT, message);
    }
  }
}
