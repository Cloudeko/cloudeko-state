package dev.cloudeko.state.impl;

import dev.cloudeko.state.api.v1.Condition;
import dev.cloudeko.state.api.v1.Entry;
import dev.cloudeko.state.api.v1.SetEntryRequest;
import dev.cloudeko.state.connection.EntryKey;
import dev.cloudeko.state.connection.EntryValue;
import dev.cloudeko.state.connection.Etag;
import dev.cloudeko.state.connection.TimeToLive;
import dev.cloudeko.state.driver.ConditionException;
import dev.cloudeko.state.driver.Store;
import dev.cloudeko.state.driver.StoreEntry;
import io.vertx.core.Future;
import io.vertx.core.buffer.Buffer;
import io.vertx.grpc.common.GrpcStatus;
import io.vertx.grpc.server.GrpcServerRequest;
import io.vertx.grpc.server.GrpcServerResponse;
import io.vertx.grpc.server.StatusException;
import java.time.Duration;

/**
 * Handles {@code SetEntry}: writes the value of a key, and answers the entry. The condition {@code absent} writes only
 * a key without a live entry, and {@code etag} only the entry with that etag. A condition that does not hold fails
 * the call with {@code ABORTED}.
 */
final class SetEntryHandler extends StateHandler<SetEntryRequest, Entry> {

  private static final String CONDITION_NOT_SET = "Field 'condition' must set 'absent' or 'etag'.";

  @Override
  public void handle(GrpcServerRequest<SetEntryRequest, Entry> grpcRequest) {
    grpcRequest.handler(request -> setEntry(request, grpcRequest.response()));
  }

  private void setEntry(SetEntryRequest request, GrpcServerResponse<?, Entry> response) {
    Future<StoreEntry> entry = write(connection().getStore(), request);
    entry.onSuccess(written -> response.end(written.toProtobuf()));
    entry.onFailure(failure -> endWithFailure(response, failure));
  }

  private Future<StoreEntry> write(Store store, SetEntryRequest request) {
    String key = new EntryKey(request.getKey()).key();
    Buffer json = new EntryValue(request.hasValue() ? request.getValue() : null).json();
    Duration ttl = new TimeToLive(request).duration();
    if (!request.hasCondition()) {
      return store.set(key, json, ttl);
    }
    Condition condition = request.getCondition();
    return switch (condition.getConditionCase()) {
      case ABSENT -> store.setIfAbsent(key, json, ttl);
      case ETAG -> store.replace(key, new Etag(condition.getEtag()).etag(), json, ttl);
      case CONDITION_NOT_SET -> throw new StatusException(GrpcStatus.INVALID_ARGUMENT, CONDITION_NOT_SET);
    };
  }

  private void endWithFailure(GrpcServerResponse<?, Entry> response, Throwable failure) {
    if (failure instanceof ConditionException condition) {
      response.status(GrpcStatus.ABORTED).statusMessage(condition.getMessage()).end();
      return;
    }
    fail(response, failure);
  }
}
