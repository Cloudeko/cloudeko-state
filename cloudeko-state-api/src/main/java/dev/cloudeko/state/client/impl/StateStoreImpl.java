package dev.cloudeko.state.client.impl;

import com.google.protobuf.Empty;
import com.google.protobuf.InvalidProtocolBufferException;
import com.google.protobuf.Value;
import com.google.protobuf.util.Durations;
import com.google.protobuf.util.JsonFormat;
import com.google.protobuf.util.Timestamps;
import dev.cloudeko.state.api.v1.Condition;
import dev.cloudeko.state.api.v1.DeleteEntriesRequest;
import dev.cloudeko.state.api.v1.DeleteEntriesResponse;
import dev.cloudeko.state.api.v1.DeleteEntryRequest;
import dev.cloudeko.state.api.v1.DeleteEntryResponse;
import dev.cloudeko.state.api.v1.Entry;
import dev.cloudeko.state.api.v1.GetEntryRequest;
import dev.cloudeko.state.api.v1.ListEntriesRequest;
import dev.cloudeko.state.api.v1.ListEntriesResponse;
import dev.cloudeko.state.api.v1.SetEntryRequest;
import dev.cloudeko.state.api.v1.StateServiceGrpcClient;
import dev.cloudeko.state.client.ConnectOptions;
import dev.cloudeko.state.client.DeleteOptions;
import dev.cloudeko.state.client.SetOptions;
import dev.cloudeko.state.client.StateEntry;
import dev.cloudeko.state.client.StateEntryStream;
import dev.cloudeko.state.client.StateException;
import dev.cloudeko.state.client.StateStore;
import io.vertx.core.Future;
import io.vertx.core.json.DecodeException;
import io.vertx.core.json.EncodeException;
import io.vertx.core.json.Json;
import io.vertx.grpc.common.GrpcStatus;
import java.time.Instant;

final class StateStoreImpl implements StateStore {

  private static final String BOTH_CONDITIONS = "Fields 'ifAbsent' and 'etag' must not both be set.";

  private final StateClientImpl client;
  private final String name;
  private final StoreConnection connection;

  StateStoreImpl(StateClientImpl client, String name, ConnectOptions options) {
    this.client = client;
    this.name = name;
    this.connection = new StoreConnection(client, name, options);
  }

  Future<Void> connect() {
    return connection.connect();
  }

  @Override
  public String getName() {
    return name;
  }

  @Override
  public Future<StateEntry> get(String key) {
    GetEntryRequest request = GetEntryRequest.newBuilder().setKey(key).build();
    Future<StateEntry> entry = connection.send(StateServiceGrpcClient.GetEntry, request).map(this::toStateEntry);
    return entry.recover(failure -> failure instanceof StateException exception
        && exception.getStatus() == GrpcStatus.NOT_FOUND ? Future.succeededFuture() : Future.failedFuture(failure));
  }

  @Override
  public Future<StateEntry> set(String key, Object value) {
    return set(key, value, new SetOptions());
  }

  @Override
  public Future<StateEntry> set(String key, Object value, SetOptions options) {
    SetEntryRequest request;
    try {
      request = setRequest(key, value, options);
    } catch (IllegalArgumentException failure) {
      return Future.failedFuture(failure);
    }
    return connection.send(StateServiceGrpcClient.SetEntry, request).map(this::toStateEntry);
  }

  @Override
  public Future<Boolean> delete(String key) {
    return delete(key, new DeleteOptions());
  }

  @Override
  public Future<Boolean> delete(String key, DeleteOptions options) {
    DeleteEntryRequest.Builder request = DeleteEntryRequest.newBuilder().setKey(key);
    if (options.getEtag() != null) {
      request.setCondition(Condition.newBuilder().setEtag(options.getEtag()));
    }
    return connection.send(StateServiceGrpcClient.DeleteEntry, request.build()).map(DeleteEntryResponse::getDeleted);
  }

  @Override
  public StateEntryStream list(String prefix) {
    return new StateEntryStreamImpl(client.getVertx().getOrCreateContext(), this, prefix);
  }

  @Override
  public Future<Long> deleteAll(String prefix) {
    DeleteEntriesRequest request = DeleteEntriesRequest.newBuilder().setPrefix(prefix).build();
    return connection.send(StateServiceGrpcClient.DeleteEntries, request).map(DeleteEntriesResponse::getDeleted);
  }

  @Override
  public Future<Void> close() {
    client.forget(this);
    return connection.close();
  }

  Future<ListEntriesResponse> listPage(String prefix, String pageToken) {
    ListEntriesRequest request = ListEntriesRequest.newBuilder().setPrefix(prefix).setPageToken(pageToken).build();
    return connection.send(StateServiceGrpcClient.ListEntries, request);
  }

  StateEntry toStateEntry(Entry entry) {
    Instant expireTime = entry.hasExpireTime() ? Instant.ofEpochMilli(Timestamps.toMillis(entry.getExpireTime())) : null;
    StateEntry stateEntry = new StateEntry().setKey(entry.getKey()).setEtag(entry.getEtag()).setExpireTime(expireTime);
    return stateEntry.setValue(toJson(entry.getValue()));
  }

  private SetEntryRequest setRequest(String key, Object value, SetOptions options) {
    if (options.isIfAbsent() && options.getEtag() != null) {
      throw new IllegalArgumentException(BOTH_CONDITIONS);
    }
    SetEntryRequest.Builder request = SetEntryRequest.newBuilder().setKey(key).setValue(toProtobuf(value));
    if (options.isIfAbsent()) {
      request.setCondition(Condition.newBuilder().setAbsent(Empty.getDefaultInstance()));
    }
    if (options.getEtag() != null) {
      request.setCondition(Condition.newBuilder().setEtag(options.getEtag()));
    }
    if (options.getTtl() != null) {
      request.setTtl(Durations.fromMillis(options.getTtl()));
    }
    return request.build();
  }

  private Value toProtobuf(Object json) {
    Value.Builder value = Value.newBuilder();
    try {
      JsonFormat.parser().merge(Json.encode(json), value);
    } catch (EncodeException | InvalidProtocolBufferException failure) {
      String message = "A value of type '" + json.getClass().getName() + "' is not a JSON value.";
      throw new IllegalArgumentException(message, failure);
    }
    return value.build();
  }

  private Object toJson(Value value) {
    try {
      return Json.decodeValue(JsonFormat.printer().omittingInsignificantWhitespace().print(value));
    } catch (DecodeException | InvalidProtocolBufferException failure) {
      throw new IllegalStateException("The service returned a value that is not JSON.", failure);
    }
  }
}
