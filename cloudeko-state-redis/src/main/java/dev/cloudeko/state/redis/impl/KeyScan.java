package dev.cloudeko.state.redis.impl;

import io.vertx.core.Future;
import io.vertx.redis.client.RedisAPI;
import io.vertx.redis.client.Response;
import java.util.ArrayList;
import java.util.List;

/**
 * The Redis keys that start with a text, found with {@code SCAN} and a pattern that has the glob characters of the
 * text escaped. A key that is written or deleted during the scan may be found or not, as {@code SCAN} says.
 */
final class KeyScan {

  /**
   * How many keys one {@code SCAN} looks at, and one {@code DEL} deletes.
   */
  static final int BATCH_SIZE = 1000;

  private final RedisAPI redis;
  private final String pattern;
  private final List<String> keys = new ArrayList<>();

  KeyScan(RedisAPI redis, String prefix) {
    this.redis = redis;
    StringBuilder glob = new StringBuilder();
    for (char character : prefix.toCharArray()) {
      if ("*?[]\\^".indexOf(character) >= 0) {
        glob.append('\\');
      }
      glob.append(character);
    }
    this.pattern = glob.append('*').toString();
  }

  /**
   * Scans the keys. It is called once.
   *
   * @return every key that starts with the text, in no order
   */
  Future<List<String>> keys() {
    return scan("0");
  }

  private Future<List<String>> scan(String cursor) {
    List<String> arguments = List.of(cursor, "MATCH", pattern, "COUNT", Integer.toString(BATCH_SIZE));
    return redis.scan(arguments).compose(this::collect);
  }

  private Future<List<String>> collect(Response page) {
    page.get(1).forEach(key -> keys.add(key.toString()));
    String nextCursor = page.get(0).toString();
    return nextCursor.equals("0") ? Future.succeededFuture(keys) : scan(nextCursor);
  }
}
