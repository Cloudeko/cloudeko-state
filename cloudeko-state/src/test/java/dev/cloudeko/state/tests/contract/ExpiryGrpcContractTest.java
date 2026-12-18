package dev.cloudeko.state.tests.contract;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.protobuf.Duration;
import com.google.protobuf.Empty;
import com.google.protobuf.Value;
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
import io.vertx.grpc.common.GrpcStatus;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public abstract class ExpiryGrpcContractTest extends GrpcContractTest {

  private String token;
  private Entry entryWithTtl;

  private SetEntryRequest.Builder set(String key, String value) {
    return SetEntryRequest.newBuilder().setKey(key).setValue(Value.newBuilder().setStringValue(value));
  }

  @BeforeEach
  void writeAnExpiredEntry() throws TimeoutException {
    token = connect();
    Duration ttl = Duration.newBuilder().setNanos(1).build();
    entryWithTtl = send(StateServiceGrpcClient.SetEntry, set("anne/7", "expired").setTtl(ttl).build(), token);
    send(StateServiceGrpcClient.SetEntry, set("anne/8", "live").build(), token);
  }

  @Test
  void neverAnswersAnExpiredEntry() throws TimeoutException {
    GetEntryRequest request = GetEntryRequest.newBuilder().setKey("anne/7").build();

    Throwable failure = fail(StateServiceGrpcClient.GetEntry, request, token);

    assertFailure(failure, GrpcStatus.NOT_FOUND, "'anne/7'");
  }

  @Test
  void neverListsAnExpiredEntry() throws TimeoutException {
    ListEntriesRequest request = ListEntriesRequest.newBuilder().setPrefix("anne/").build();

    ListEntriesResponse page = send(StateServiceGrpcClient.ListEntries, request, token);

    assertThat(page.getEntriesList()).extracting(Entry::getKey).containsExactly("anne/8");
  }

  @Test
  void writesOverAnExpiredEntryIfAbsent() throws TimeoutException {
    Condition absent = Condition.newBuilder().setAbsent(Empty.getDefaultInstance()).build();

    Entry entry = send(StateServiceGrpcClient.SetEntry, set("anne/7", "new").setCondition(absent).build(), token);

    assertThat(entry.getValue().getStringValue()).isEqualTo("new");
  }

  @Test
  void refusesTheEtagOfAnExpiredEntry() throws TimeoutException {
    Condition etag = Condition.newBuilder().setEtag(entryWithTtl.getEtag()).build();

    Throwable failure = fail(StateServiceGrpcClient.SetEntry, set("anne/7", "new").setCondition(etag).build(), token);

    assertFailure(failure, GrpcStatus.ABORTED, "'anne/7'");
  }

  @Test
  void deletesNoExpiredEntry() throws TimeoutException {
    DeleteEntryRequest request = DeleteEntryRequest.newBuilder().setKey("anne/7").build();

    DeleteEntryResponse response = send(StateServiceGrpcClient.DeleteEntry, request, token);

    assertThat(response.getDeleted()).as("deleted").isFalse();
  }

  @Test
  void countsNoExpiredEntryInADelete() throws TimeoutException {
    DeleteEntriesRequest request = DeleteEntriesRequest.newBuilder().setPrefix("anne/").build();

    DeleteEntriesResponse response = send(StateServiceGrpcClient.DeleteEntries, request, token);

    assertThat(response.getDeleted()).isEqualTo(1);
  }
}
