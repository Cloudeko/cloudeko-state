package dev.cloudeko.state.impl;

import com.google.protobuf.InvalidProtocolBufferException;
import com.google.protobuf.util.Durations;
import com.google.protobuf.util.JsonFormat;
import dev.cloudeko.state.api.v1.Condition.ConditionCase;
import dev.cloudeko.state.api.v1.Entry;
import dev.cloudeko.state.api.v1.SetEntryRequest;
import dev.cloudeko.state.connection.internal.Entries;
import dev.cloudeko.state.driver.Condition;
import dev.cloudeko.state.driver.StoreEntry;
import io.vertx.core.Future;
import io.vertx.core.buffer.Buffer;
import io.vertx.grpc.common.GrpcStatus;
import io.vertx.grpc.server.GrpcServerRequest;
import io.vertx.grpc.server.GrpcServerResponse;
import io.vertx.grpc.server.StatusException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

final class SetEntryHandler extends StateHandler<SetEntryRequest, Entry> {

  private static final String CONDITION_NOT_SET = "Field 'condition' must set 'absent' or 'etag'.";
  private static final int MAX_VALUE_BYTES = 1024 * 1024;
  private static final Duration MAX_TTL = Duration.ofDays(365);

  @Override
  public void handle(GrpcServerRequest<SetEntryRequest, Entry> grpcRequest) {
    GrpcServerResponse<SetEntryRequest, Entry> response = grpcRequest.response();
    grpcRequest.handler(request -> {
      Future<Entry> entry = write(connection().getEntries(), request).map(StoreEntry::toProtobuf);
      entry.onSuccess(response::end);
      entry.onFailure(failure -> fail(response, failure));
    });
  }

  private Future<StoreEntry> write(Entries entries, SetEntryRequest request) {
    String key = checkKey(request.getKey());
    Buffer json = readJson(request);
    Duration ttl = request.hasTtl() ? readDuration("ttl", request.getTtl()) : null;
    if (ttl != null && (ttl.isNegative() || ttl.isZero() || ttl.compareTo(MAX_TTL) > 0)) {
      String text = Durations.toString(request.getTtl());
      throw new StatusException(GrpcStatus.INVALID_ARGUMENT, "Field 'ttl' must be longer than 0s and at most 31536000s,"
          + " not " + text + ".");
    }
    String etag = request.getCondition().getEtag();
    ConditionCase conditionCase = request.getCondition().getConditionCase();
    Condition condition = !request.hasCondition() ? new Condition.None() : switch (conditionCase) {
      case ABSENT -> new Condition.Absent();
      case ETAG -> new Condition.Matches(checkEtag(etag));
      case CONDITION_NOT_SET -> throw new StatusException(GrpcStatus.INVALID_ARGUMENT, CONDITION_NOT_SET);
    };
    return entries.set(key, json, ttl, condition);
  }

  private Buffer readJson(SetEntryRequest request) {
    if (!request.hasValue()) {
      throw new StatusException(GrpcStatus.INVALID_ARGUMENT, "Field 'value' is missing.");
    }
    String text;
    try {
      text = JsonFormat.printer().omittingInsignificantWhitespace().print(request.getValue());
    } catch (InvalidProtocolBufferException | IllegalArgumentException failure) {
      throw new StatusException(GrpcStatus.INVALID_ARGUMENT, "Field 'value' is not a JSON value.");
    }
    byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
    if (bytes.length > MAX_VALUE_BYTES) {
      String message = "Field 'value' must be at most 1048576 bytes as JSON, not " + bytes.length + " bytes.";
      throw new StatusException(GrpcStatus.INVALID_ARGUMENT, message);
    }
    return Buffer.buffer(bytes);
  }
}
