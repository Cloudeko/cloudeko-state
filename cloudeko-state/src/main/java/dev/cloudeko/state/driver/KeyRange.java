package dev.cloudeko.state.driver;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.util.Arrays;
import java.util.Comparator;

/**
 * The keys under a prefix that sort after a key, by their UTF-8 bytes, which is also code point order. No key ends with
 * {@code /}, so no key equals a prefix.
 *
 * @param prefix the prefix: empty, or ending with {@code /}
 * @param after the previous page's last key, which starts with the prefix, or {@code null} for the first page
 */
public record KeyRange(String prefix, String after) {

  /**
   * Orders keys by their UTF-8 bytes, each byte unsigned. Every store lists its keys in this order.
   */
  public static final Comparator<String> KEY_ORDER = Comparator.comparing(key -> key.getBytes(UTF_8),
      Arrays::compareUnsigned);

  /**
   * Returns the key that the range starts after: the previous page's last key, or else the prefix.
   *
   * @return the key, which is not in the range, or {@code null} for the empty prefix's first page
   */
  public String lowerBound() {
    if (after != null) {
      return after;
    }
    return prefix.isEmpty() ? null : prefix;
  }

  /**
   * Returns the key that the range ends before: the prefix with its last UTF-8 byte raised by one, so {@code anne/}
   * ends before {@code anne0}.
   *
   * @return the key, which is not in the range, or {@code null} for the empty prefix
   */
  public String upperBound() {
    if (prefix.isEmpty()) {
      return null;
    }
    byte[] bytes = prefix.getBytes(UTF_8);
    bytes[bytes.length - 1]++;
    return new String(bytes, UTF_8);
  }
}
