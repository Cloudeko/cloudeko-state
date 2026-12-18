package dev.cloudeko.state.client;

import io.vertx.codegen.annotations.VertxGen;
import io.vertx.core.Future;

/**
 * A connection to one store of the state service. A <i>key</i> is 1 to 1024 bytes of non-empty segments separated by
 * {@code /}, such as {@code anne/7}. A <i>prefix</i> is empty, or one or more segments followed by {@code /}, such as
 * {@code anne/}, and matches whole segments. A value is any JSON value: a {@code JsonObject}, a {@code JsonArray}, a
 * {@code String}, a {@code Number}, a {@code Boolean} or {@code null}, at most 1 MiB as JSON.
 *
 * <h2><a id="reconnect">Connecting again</a></h2>
 *
 * <p>
 * The connection ends after its idle timeout without a call, and when the service restarts. When a call fails with
 * {@code UNAUTHENTICATED}, the store connects again with the options it was given and repeats the call once. Calls
 * that fail at the same time share one new connection.
 *
 * <p>
 * Every method may be called from any thread or Vert.x context, and calls run at the same time.
 *
 * @see StateClient
 */
@VertxGen
public interface StateStore {

  /**
   * @return the name of the store
   */
  String getName();

  /**
   * Returns the entry of a key. An entry past its expiry is never returned. The call fails with a
   * {@link StateException} with {@code INVALID_ARGUMENT} when the key is not a key.
   *
   * @param key the key
   * @return the entry, or {@code null} when the key has no entry, or a failure as listed above
   */
  Future<StateEntry> get(String key);

  /**
   * Writes the value of a key, whatever entry the key has, with no expiry.
   *
   * @param key the key
   * @param value the JSON value
   * @return the entry with its new etag, or a failure as {@link #set(String, Object, SetOptions)} lists it
   */
  Future<StateEntry> set(String key, Object value);

  /**
   * Writes the value of a key when the condition of the options holds. The call fails with:
   * <ul>
   * <li>{@link IllegalArgumentException} when both {@code ifAbsent} and {@code etag} are set</li>
   * <li>{@link StateException} with {@code ABORTED} when the condition does not hold</li>
   * <li>{@link StateException} with {@code INVALID_ARGUMENT} when the key is not a key, the value is not JSON or has
   * more than 1 MiB, or the ttl is longer than 365 days</li>
   * </ul>
   *
   * @param key the key
   * @param value the JSON value
   * @param options the expiry and the condition of the write
   * @return the entry with its new etag, or a failure as listed above
   */
  Future<StateEntry> set(String key, Object value, SetOptions options);

  /**
   * Deletes the entry of a key.
   *
   * @param key the key
   * @return {@code true} when an entry was deleted, {@code false} when the key had none, or a failure as
   * {@link #delete(String, DeleteOptions)} lists it
   */
  Future<Boolean> delete(String key);

  /**
   * Deletes the entry of a key when the condition of the options holds. The call fails with:
   * <ul>
   * <li>{@link StateException} with {@code ABORTED} when the condition does not hold</li>
   * <li>{@link StateException} with {@code INVALID_ARGUMENT} when the key is not a key</li>
   * </ul>
   *
   * @param key the key
   * @param options the condition of the delete
   * @return {@code true} when an entry was deleted, {@code false} when the key had none, or a failure as listed above
   */
  Future<Boolean> delete(String key, DeleteOptions options);

  /**
   * Lists the entries under a prefix, in the order of their keys. The stream reads one page of entries at a time, as
   * it is asked for more, and ends after the last page. It fails with a {@link StateException} with
   * {@code INVALID_ARGUMENT} when the prefix is not a prefix.
   *
   * @param prefix the prefix, or an empty prefix for every entry of the store
   * @return the entries, which the stream starts to read once it has a handler
   */
  StateEntryStream list(String prefix);

  /**
   * Deletes every entry under a prefix. The call fails with a {@link StateException} with {@code INVALID_ARGUMENT}
   * when the prefix is not a prefix.
   *
   * @param prefix the prefix, or an empty prefix for every entry of the store
   * @return the number of entries that were deleted, or a failure as listed above
   */
  Future<Long> deleteAll(String prefix);

  /**
   * Disconnects the store. Every later call fails with an {@link IllegalStateException}.
   *
   * @return done once the service ended the connection
   */
  Future<Void> close();
}
