package dev.cloudeko.state.impl;

import dev.cloudeko.state.api.v1.Condition;
import dev.cloudeko.state.api.v1.DeleteEntryRequest;
import dev.cloudeko.state.api.v1.DeleteEntryResponse;
import dev.cloudeko.state.connection.EntryKey;
import dev.cloudeko.state.connection.Etag;
import dev.cloudeko.state.driver.ConditionException;
import dev.cloudeko.state.driver.Store;
import io.vertx.core.Future;
import io.vertx.grpc.common.GrpcStatus;
import io.vertx.grpc.server.GrpcServerRequest;
import io.vertx.grpc.server.GrpcServerResponse;
import io.vertx.grpc.server.StatusException;

/**
 * Handles {@code DeleteEntry}: deletes the entry of a key, and answers whether there was one. The condition
 * {@code etag} deletes only the entry with that etag, and fails the call with {@code ABORTED} when it does not hold.
 */
final class DeleteEntryHandler extends StateHandler<DeleteEntryRequest, DeleteEntryResponse> {

  private static final String ABSENT_CONDITION = "Field 'condition.absent' is not a condition of a delete.";
  private static final String CONDITION_NOT_SET = "Field 'condition' must set 'etag'.";

  @Override
  public void handle(GrpcServerRequest<DeleteEntryRequest, DeleteEntryResponse> grpcRequest) {
    grpcRequest.handler(request -> deleteEntry(request, grpcRequest.response()));
  }

  private void deleteEntry(DeleteEntryRequest request, GrpcServerResponse<?, DeleteEntryResponse> response) {
    Future<Boolean> deletion = delete(connection().getStore(), request);
    deletion.onSuccess(hasEntry -> response.end(DeleteEntryResponse.newBuilder().setDeleted(hasEntry).build()));
    deletion.onFailure(failure -> endWithFailure(response, failure));
  }

  private Future<Boolean> delete(Store store, DeleteEntryRequest request) {
    String key = new EntryKey(request.getKey()).key();
    if (!request.hasCondition()) {
      return store.delete(key);
    }
    Condition condition = request.getCondition();
    return switch (condition.getConditionCase()) {
      case ETAG -> store.delete(key, new Etag(condition.getEtag()).etag()).map(true);
      case ABSENT -> throw new StatusException(GrpcStatus.INVALID_ARGUMENT, ABSENT_CONDITION);
      case CONDITION_NOT_SET -> throw new StatusException(GrpcStatus.INVALID_ARGUMENT, CONDITION_NOT_SET);
    };
  }

  private void endWithFailure(GrpcServerResponse<?, DeleteEntryResponse> response, Throwable failure) {
    if (failure instanceof ConditionException condition) {
      response.status(GrpcStatus.ABORTED).statusMessage(condition.getMessage()).end();
      return;
    }
    fail(response, failure);
  }
}
