package dev.cloudeko.state.tests.contract;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.protobuf.Duration;
import com.google.protobuf.Empty;
import com.google.protobuf.Value;
import com.google.protobuf.util.Durations;
import dev.cloudeko.state.api.v1.Condition;
import dev.cloudeko.state.api.v1.DeleteEntryRequest;
import dev.cloudeko.state.api.v1.Entry;
import dev.cloudeko.state.api.v1.GetEntryRequest;
import dev.cloudeko.state.api.v1.SetEntryRequest;
import dev.cloudeko.state.api.v1.StateServiceGrpcClient;
import io.vertx.grpc.common.GrpcStatus;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

public abstract class WriteValidationGrpcContractTest extends GrpcContractTest {

  private static final Value VALUE = Value.newBuilder().setStringValue("cart").build();

  private SetEntryRequest.Builder set(String key) {
    return SetEntryRequest.newBuilder().setKey(key).setValue(VALUE);
  }

  @Test
  void refusesARequestWithoutAValue() throws TimeoutException {
    String token = connect();
    SetEntryRequest request = SetEntryRequest.newBuilder().setKey("anne/7").build();

    Throwable failure = fail(StateServiceGrpcClient.SetEntry, request, token);

    assertFailure(failure, GrpcStatus.INVALID_ARGUMENT, "'value'");
  }

  @Test
  void refusesAValueOfMoreThan1MiB() throws TimeoutException {
    String token = connect();
    Value value = Value.newBuilder().setStringValue("a".repeat(1024 * 1024 - 1)).build();

    Throwable failure = fail(StateServiceGrpcClient.SetEntry, set("anne/7").setValue(value).build(), token);

    assertFailure(failure, GrpcStatus.INVALID_ARGUMENT, "'value'");
  }

  @Test
  void takesAValueOf1MiB() throws TimeoutException {
    String token = connect();
    Value value = Value.newBuilder().setStringValue("a".repeat(1024 * 1024 - 2)).build();
    GetEntryRequest get = GetEntryRequest.newBuilder().setKey("anne/7").build();

    send(StateServiceGrpcClient.SetEntry, set("anne/7").setValue(value).build(), token);
    Entry entry = send(StateServiceGrpcClient.GetEntry, get, token);

    assertThat(entry.getValue()).isEqualTo(value);
  }

  @ParameterizedTest
  @CsvSource(delimiter = '|', textBlock = """
      0        | 0
      -1       | 0
      31536000 | 1
      """)
  void refusesATtlOutOfRange(long seconds, int nanos) throws TimeoutException {
    String token = connect();
    Duration ttl = Duration.newBuilder().setSeconds(seconds).setNanos(nanos).build();

    Throwable failure = fail(StateServiceGrpcClient.SetEntry, set("anne/7").setTtl(ttl).build(), token);

    assertFailure(failure, GrpcStatus.INVALID_ARGUMENT, "'ttl'");
  }

  @Test
  void takesATtlOf365Days() throws TimeoutException {
    String token = connect();
    SetEntryRequest request = set("anne/7").setTtl(Durations.fromDays(365)).build();

    Entry entry = send(StateServiceGrpcClient.SetEntry, request, token);

    assertThat(entry.hasExpireTime()).as("has an expire time").isTrue();
  }

  @Test
  void refusesAnEmptyEtag() throws TimeoutException {
    String token = connect();
    SetEntryRequest request = set("anne/7").setCondition(Condition.newBuilder().setEtag("")).build();

    Throwable failure = fail(StateServiceGrpcClient.SetEntry, request, token);

    assertFailure(failure, GrpcStatus.INVALID_ARGUMENT, "'condition.etag'");
  }

  @Test
  void refusesAnEmptyEtagOnADelete() throws TimeoutException {
    String token = connect();
    Condition etag = Condition.newBuilder().setEtag("").build();
    DeleteEntryRequest request = DeleteEntryRequest.newBuilder().setKey("anne/7").setCondition(etag).build();

    Throwable failure = fail(StateServiceGrpcClient.DeleteEntry, request, token);

    assertFailure(failure, GrpcStatus.INVALID_ARGUMENT, "Field 'condition.etag' must not be empty.");
  }

  @Test
  void refusesAnEmptyCondition() throws TimeoutException {
    String token = connect();
    SetEntryRequest request = set("anne/7").setCondition(Condition.getDefaultInstance()).build();

    Throwable failure = fail(StateServiceGrpcClient.SetEntry, request, token);

    assertFailure(failure, GrpcStatus.INVALID_ARGUMENT, "'condition'");
  }

  @Test
  void refusesAbsentOnADelete() throws TimeoutException {
    String token = connect();
    Condition absent = Condition.newBuilder().setAbsent(Empty.getDefaultInstance()).build();
    DeleteEntryRequest request = DeleteEntryRequest.newBuilder().setKey("anne/7").setCondition(absent).build();

    Throwable failure = fail(StateServiceGrpcClient.DeleteEntry, request, token);

    assertFailure(failure, GrpcStatus.INVALID_ARGUMENT, "'condition.absent'");
  }
}
