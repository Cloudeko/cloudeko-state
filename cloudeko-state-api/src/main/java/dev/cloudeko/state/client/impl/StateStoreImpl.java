package dev.cloudeko.state.client.impl;

import com.google.protobuf.Empty;
import com.google.protobuf.util.Durations;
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
import io.vertx.grpc.common.GrpcStatus;
import java.time.Instant;

/**
 * A {@link StateStore} over a {@link StoreConnection}, which sends its calls with the token of the connection.
 */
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

  /**
   * Opens the first connection of the store.
   *
   * @return done once the service returned the token, or the failure of {@code Connect}
   */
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
    return entry.recover(failure -> ignoreStatus(failure, GrpcStatus.NOT_FOUND));
  }

  @Override
  public Future<StateEntry> set(String key, Object value) {
    return set(key, value, new SetOptions());
  }

  @Override
  public Future<StateEntry> set(String key, Object value, SetOptions options) {
    Future<SetEntryRequest> request = Future.future(promise -> promise.complete(setRequest(key, value, options)));
    Future<Entry> entry = request.compose(setRequest -> connection.send(StateServiceGrpcClient.SetEntry, setRequest));
    return entry.map(this::toStateEntry);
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

  /**
   * Reads one page of the entries under a prefix.
   *
   * @param prefix the prefix
   * @param pageToken the token of the page, empty for the first page
   * @return the page
   */
  Future<ListEntriesResponse> listPage(String prefix, String pageToken) {
    ListEntriesRequest request = ListEntriesRequest.newBuilder().setPrefix(prefix).setPageToken(pageToken).build();
    return connection.send(StateServiceGrpcClient.ListEntries, request);
  }

  StateEntry toStateEntry(Entry entry) {
    Instant expireTime = entry.hasExpireTime() ? Instant.ofEpochMilli(Timestamps.toMillis(entry.getExpireTime())) : null;
    StateEntry stateEntry = new StateEntry().setKey(entry.getKey()).setEtag(entry.getEtag()).setExpireTime(expireTime);
    return stateEntry.setValue(new EntryValue(entry.getValue()).toJson());
  }

  private <Result> Future<Result> ignoreStatus(Throwable failure, GrpcStatus status) {
    boolean hasStatus = failure instanceof StateException exception && exception.getStatus() == status;
    return hasStatus ? Future.succeededFuture() : Future.failedFuture(failure);
  }

  private SetEntryRequest setRequest(String key, Object value, SetOptions options) {
    if (options.isIfAbsent() && options.getEtag() != null) {
      throw new IllegalArgumentException(BOTH_CONDITIONS);
    }
    SetEntryRequest.Builder request = SetEntryRequest.newBuilder().setKey(key).setValue(new EntryValue(value).toProtobuf());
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

}
