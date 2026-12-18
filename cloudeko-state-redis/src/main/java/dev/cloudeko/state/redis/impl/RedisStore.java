package dev.cloudeko.state.redis.impl;

import dev.cloudeko.state.driver.ConditionException;
import dev.cloudeko.state.driver.Page;
import dev.cloudeko.state.driver.Store;
import dev.cloudeko.state.driver.StoreEntry;
import io.vertx.core.Future;
import io.vertx.core.buffer.Buffer;
import io.vertx.redis.client.Command;
import io.vertx.redis.client.Redis;
import io.vertx.redis.client.RedisAPI;
import io.vertx.redis.client.Request;
import io.vertx.redis.client.Response;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * A {@link Store} as the Redis hashes {@code <STORE>:<KEY>}, with the fields {@code value}, {@code etag} and, for an
 * entry that expires, {@code expire} in epoch milliseconds, which is also the expiry of the hash in Redis. A write or
 * a delete with a condition is one Lua script, so it is atomic. An etag is 16 random bytes in base64url. Listing
 * scans the keys of the prefix and sorts them, so each page reads every key under the prefix, then reads the entries
 * of the page in one batch.
 */
final class RedisStore implements Store {

  private static final int ETAG_LENGTH = 16;

  private static final String SET = """
      local current = redis.call('HGET', KEYS[1], 'etag')
      if ARGV[1] == 'absent' and current then return 0 end
      if ARGV[1] == 'etag' and current ~= ARGV[2] then return 0 end
      redis.call('DEL', KEYS[1])
      redis.call('HSET', KEYS[1], 'value', ARGV[3], 'etag', ARGV[4])
      if ARGV[5] ~= '' then
        redis.call('HSET', KEYS[1], 'expire', ARGV[5])
        redis.call('PEXPIREAT', KEYS[1], ARGV[5])
      end
      return 1
      """;

  private static final String DELETE = """
      local current = redis.call('HGET', KEYS[1], 'etag')
      if ARGV[1] == 'etag' and current ~= ARGV[2] then return -1 end
      if not current then return 0 end
      redis.call('DEL', KEYS[1])
      return 1
      """;

  private final Redis client;
  private final RedisAPI redis;
  private final String name;
  private final SecureRandom random = new SecureRandom();

  RedisStore(Redis client, String name) {
    this.client = client;
    this.redis = RedisAPI.api(client);
    this.name = name;
  }

  @Override
  public Future<Optional<StoreEntry>> get(String key) {
    return client.send(fieldsOf(key)).map(fields -> Optional.ofNullable(toStoreEntry(key, fields)));
  }

  @Override
  public Future<StoreEntry> set(String key, Buffer json, Duration ttl) {
    return write("always", "", key, json, ttl);
  }

  @Override
  public Future<StoreEntry> setIfAbsent(String key, Buffer json, Duration ttl) {
    return write("absent", "", key, json, ttl);
  }

  @Override
  public Future<StoreEntry> replace(String key, String etag, Buffer json, Duration ttl) {
    return write("etag", etag, key, json, ttl);
  }

  @Override
  public Future<Boolean> delete(String key) {
    return redis.eval(List.of(DELETE, "1", redisKey(key), "always", "")).map(count -> count.toInteger() == 1);
  }

  @Override
  public Future<Void> delete(String key, String etag) {
    Future<Response> result = redis.eval(List.of(DELETE, "1", redisKey(key), "etag", etag));
    return result.compose(count -> checkCondition(count.toInteger() != -1, key));
  }

  @Override
  public Future<Page> list(String prefix, int size, String lastKey) {
    Future<List<String>> keys = new KeyScan(redis, redisKey(prefix)).keys();
    return keys.compose(redisKeys -> readPage(keysAfter(redisKeys, lastKey), size));
  }

  @Override
  public Future<Long> deleteAll(String prefix) {
    return new KeyScan(redis, redisKey(prefix)).keys().compose(this::deleteKeys);
  }

  private Future<StoreEntry> write(String mode, String etag, String key, Buffer json, Duration ttl) {
    Instant expireTime = ttl == null ? null : Instant.ofEpochMilli(Instant.now().plus(ttl).toEpochMilli());
    StoreEntry entry = new StoreEntry(key, json, newEtag(), expireTime);
    String expire = expireTime == null ? "" : Long.toString(expireTime.toEpochMilli());
    String text = json.toString(StandardCharsets.UTF_8);
    Future<Response> result = redis.eval(List.of(SET, "1", redisKey(key), mode, etag, text, entry.etag(), expire));
    return result.compose(count -> checkCondition(count.toInteger() == 1, key)).map(entry);
  }

  private Future<Void> checkCondition(boolean holds, String key) {
    return holds ? Future.succeededFuture() : Future.failedFuture(new ConditionException(key));
  }

  /**
   * Returns the keys of the store after the last key, in order, without the name of the store in front.
   */
  private List<String> keysAfter(List<String> redisKeys, String lastKey) {
    Stream<String> keys = redisKeys.stream().map(key -> key.substring(name.length() + 1));
    return keys.filter(key -> lastKey == null || key.compareTo(lastKey) > 0).sorted().toList();
  }

  private Future<Page> readPage(List<String> keys, int size) {
    List<String> pageKeys = keys.subList(0, Math.min(size, keys.size()));
    if (pageKeys.isEmpty()) {
      return Future.succeededFuture(new Page(List.of(), false));
    }
    Future<List<Response>> fields = client.batch(pageKeys.stream().map(this::fieldsOf).toList());
    return fields.map(rows -> new Page(toStoreEntries(pageKeys, rows), keys.size() > size));
  }

  private List<StoreEntry> toStoreEntries(List<String> keys, List<Response> fields) {
    List<StoreEntry> entries = new ArrayList<>();
    for (int index = 0; index < keys.size(); index++) {
      StoreEntry entry = toStoreEntry(keys.get(index), fields.get(index));
      if (entry != null) {
        entries.add(entry);
      }
    }
    return entries;
  }

  private Future<Long> deleteKeys(List<String> keys) {
    List<Future<Response>> deletions = new ArrayList<>();
    for (int start = 0; start < keys.size(); start += KeyScan.BATCH_SIZE) {
      deletions.add(redis.del(keys.subList(start, Math.min(start + KeyScan.BATCH_SIZE, keys.size()))));
    }
    return Future.all(deletions).map(_ -> deletions.stream().mapToLong(deletion -> deletion.result().toLong()).sum());
  }

  private String newEtag() {
    byte[] etag = new byte[ETAG_LENGTH];
    random.nextBytes(etag);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(etag);
  }

  private String redisKey(String key) {
    return name + ":" + key;
  }

  private Request fieldsOf(String key) {
    return Request.cmd(Command.HMGET).arg(redisKey(key)).arg("value").arg("etag").arg("expire");
  }

  private StoreEntry toStoreEntry(String key, Response fields) {
    if (fields.get(0) == null || fields.get(1) == null) {
      return null;
    }
    Instant expireTime = fields.get(2) == null ? null : Instant.ofEpochMilli(fields.get(2).toLong());
    return new StoreEntry(key, fields.get(0).toBuffer(), fields.get(1).toString(), expireTime);
  }
}
