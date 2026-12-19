package dev.cloudeko.state.impl;

import dev.cloudeko.state.api.v1.Condition.ConditionCase;
import dev.cloudeko.state.api.v1.DeleteEntryRequest;
import dev.cloudeko.state.api.v1.DeleteEntryResponse;
import dev.cloudeko.state.driver.Condition;
import io.vertx.core.Future;
import io.vertx.grpc.common.GrpcStatus;
import io.vertx.grpc.server.GrpcServerRequest;
import io.vertx.grpc.server.GrpcServerResponse;
import io.vertx.grpc.server.StatusException;

final class DeleteEntryHandler extends StateHandler<DeleteEntryRequest, DeleteEntryResponse> {

  private static final String ABSENT_CONDITION = "Field 'condition.absent' is not a condition of a delete.";
  private static final String CONDITION_NOT_SET = "Field 'condition' must set 'etag'.";

  @Override
  public void handle(GrpcServerRequest<DeleteEntryRequest, DeleteEntryResponse> grpcRequest) {
    GrpcServerResponse<DeleteEntryRequest, DeleteEntryResponse> response = grpcRequest.response();
    grpcRequest.handler(request -> {
      String key = checkKey(request.getKey());
      String etag = request.getCondition().getEtag();
      ConditionCase conditionCase = request.getCondition().getConditionCase();
      Condition condition = !request.hasCondition() ? new Condition.None() : switch (conditionCase) {
        case ETAG -> new Condition.Matches(checkEtag(etag));
        case ABSENT -> throw new StatusException(GrpcStatus.INVALID_ARGUMENT, ABSENT_CONDITION);
        case CONDITION_NOT_SET -> throw new StatusException(GrpcStatus.INVALID_ARGUMENT, CONDITION_NOT_SET);
      };
      Future<Boolean> deletion = connection().getEntries().delete(key, condition);
      deletion.onSuccess(hasEntry -> response.end(DeleteEntryResponse.newBuilder().setDeleted(hasEntry).build()));
      deletion.onFailure(failure -> fail(response, failure));
    });
  }
}
