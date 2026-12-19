package dev.cloudeko.state.redis.impl;

import dev.cloudeko.state.driver.Condition;
import dev.cloudeko.state.driver.ConditionException;
import dev.cloudeko.state.driver.KeyRange;
import dev.cloudeko.state.driver.Store;
import dev.cloudeko.state.driver.StoreEntry;
import io.vertx.core.Future;
import io.vertx.redis.client.Command;
import io.vertx.redis.client.Redis;
import io.vertx.redis.client.Request;
import io.vertx.redis.client.Response;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Keeps each entry in the hash {@code <STORE>:<KEY>}, and the store's keys in the sorted set {@code <STORE>}, all with
 * the score 0, so Redis sorts them by their bytes. Each call is one Lua script, so it is atomic. A key whose hash
 * expired stays in the set until a call finds the hash gone.
 */
final class RedisStore implements Store {

  private static final int BATCH_SIZE = 1000;

  private static final String GET = """
      local fields = redis.call('HMGET', KEYS[1], 'value', 'etag', 'expire')
      if not fields[1] then
        redis.call('ZREM', KEYS[2], ARGV[1])
        return false
      end
      return {fields[1], fields[2], fields[3] or ''}
      """;

  private static final String SET = """
      local current = redis.call('HGET', KEYS[1], 'etag')
      if (ARGV[1] == 'absent' and current) or (ARGV[1] == 'matches' and current ~= ARGV[2]) then return 0 end
      redis.call('DEL', KEYS[1])
      redis.call('HSET', KEYS[1], 'value', ARGV[3], 'etag', ARGV[4])
      if ARGV[5] ~= '' then
        redis.call('HSET', KEYS[1], 'expire', ARGV[5])
        redis.call('PEXPIREAT', KEYS[1], ARGV[5])
      end
      redis.call('ZADD', KEYS[2], 0, ARGV[6])
      return 1
      """;

  private static final String DELETE = """
      local current = redis.call('HGET', KEYS[1], 'etag')
      if (ARGV[1] == 'absent' and current) or (ARGV[1] == 'matches' and current ~= ARGV[2]) then return -1 end
      redis.call('ZREM', KEYS[2], ARGV[3])
      return redis.call('DEL', KEYS[1])
      """;

  private static final String LIST = """
      local min = ARGV[2] == '' and '-' or '(' .. ARGV[2]
      local max = ARGV[3] == '' and '+' or '(' .. ARGV[3]
      local limit = tonumber(ARGV[4])
      local entries, dead, offset = {}, {}, 0
      while #entries < 4 * limit do
        local members = redis.call('ZRANGEBYLEX', KEYS[1], min, max, 'LIMIT', offset, limit)
        if #members == 0 then break end
        offset = offset + #members
        for _, member in ipairs(members) do
          local fields = redis.call('HMGET', ARGV[1] .. member, 'value', 'etag', 'expire')
          if not fields[1] then
            table.insert(dead, member)
          elseif #entries < 4 * limit then
            for _, field in ipairs({member, fields[1], fields[2], fields[3] or ''}) do table.insert(entries, field) end
          end
        end
      end
      for start = 1, #dead, 1000 do
        redis.call('ZREM', KEYS[1], unpack(dead, start, math.min(start + 999, #dead)))
      end
      return entries
      """;

  private static final String DELETE_RANGE = """
      local min = ARGV[2] == '' and '-' or '(' .. ARGV[2]
      local max = ARGV[3] == '' and '+' or '(' .. ARGV[3]
      local members = redis.call('ZRANGEBYLEX', KEYS[1], min, max, 'LIMIT', 0, tonumber(ARGV[4]))
      local count = 0
      for _, member in ipairs(members) do count = count + redis.call('DEL', ARGV[1] .. member) end
      if #members > 0 then redis.call('ZREM', KEYS[1], unpack(members)) end
      return {#members, count}
      """;

  private final Redis client;
  private final String index;
  private final String hashPrefix;

  RedisStore(Redis client, String name) {
    this.client = client;
    this.index = name;
    this.hashPrefix = name + ":";
  }

  @Override
  public Future<Optional<StoreEntry>> get(String key) {
    Request script = Request.cmd(Command.EVAL).arg(GET).arg(2).arg(hashPrefix + key).arg(index).arg(key);
    Future<Response> fields = client.send(script);
    return fields.map(values -> values == null
        ? Optional.empty()
        : Optional.of(toStoreEntry(key, values.get(0), values.get(1), values.get(2))));
  }

  @Override
  public Future<StoreEntry> set(StoreEntry entry, Condition condition) {
    String key = entry.key();
    String expire = entry.expireTime() == null ? "" : Long.toString(entry.expireTime().toEpochMilli());
    Request script = Request.cmd(Command.EVAL).arg(SET).arg(2).arg(hashPrefix + key).arg(index);
    for (String argument : toArguments(condition)) {
      script.arg(argument);
    }
    script.arg(entry.json().toString(StandardCharsets.UTF_8)).arg(entry.etag()).arg(expire).arg(key);
    Future<Response> status = client.send(script);
    return status.compose(code -> code.toInteger() == 1
        ? Future.succeededFuture(entry)
        : Future.failedFuture(new ConditionException(key)));
  }

  @Override
  public Future<Boolean> delete(String key, Condition condition) {
    Request script = Request.cmd(Command.EVAL).arg(DELETE).arg(2).arg(hashPrefix + key).arg(index);
    for (String argument : toArguments(condition)) {
      script.arg(argument);
    }
    Future<Response> count = client.send(script.arg(key));
    return count.compose(deleted -> deleted.toInteger() == -1
        ? Future.failedFuture(new ConditionException(key))
        : Future.succeededFuture(deleted.toInteger() == 1));
  }

  @Override
  public Future<List<StoreEntry>> list(KeyRange range, int limit) {
    String lowerBound = Objects.requireNonNullElse(range.lowerBound(), "");
    String upperBound = Objects.requireNonNullElse(range.upperBound(), "");
    Request script = Request.cmd(Command.EVAL).arg(LIST).arg(1).arg(index).arg(hashPrefix).arg(lowerBound);
    script.arg(upperBound).arg(limit);
    Future<Response> fields = client.send(script);
    return fields.map(values -> {
      List<StoreEntry> entries = new ArrayList<>();
      for (int start = 0; start < values.size(); start += 4) {
        String key = values.get(start).toString();
        entries.add(toStoreEntry(key, values.get(start + 1), values.get(start + 2), values.get(start + 3)));
      }
      return entries;
    });
  }

  @Override
  public Future<Long> deleteAll(KeyRange range) {
    return deleteAll(range, 0);
  }

  private Future<Long> deleteAll(KeyRange range, long count) {
    String lowerBound = Objects.requireNonNullElse(range.lowerBound(), "");
    String upperBound = Objects.requireNonNullElse(range.upperBound(), "");
    Request script = Request.cmd(Command.EVAL).arg(DELETE_RANGE).arg(1).arg(index).arg(hashPrefix).arg(lowerBound);
    script.arg(upperBound).arg(BATCH_SIZE);
    Future<Response> batch = client.send(script);
    return batch.compose(counts -> {
      long total = count + counts.get(1).toLong();
      return counts.get(0).toInteger() < BATCH_SIZE ? Future.succeededFuture(total) : deleteAll(range, total);
    });
  }

  private List<String> toArguments(Condition condition) {
    return switch (condition) {
      case Condition.None _ -> List.of("none", "");
      case Condition.Absent _ -> List.of("absent", "");
      case Condition.Matches(String etag) -> List.of("matches", etag);
    };
  }

  private StoreEntry toStoreEntry(String key, Response value, Response etag, Response expire) {
    String expireText = expire.toString();
    Instant expireTime = expireText.isEmpty() ? null : Instant.ofEpochMilli(Long.parseLong(expireText));
    return new StoreEntry(key, value.toBuffer(), etag.toString(), expireTime);
  }
}
