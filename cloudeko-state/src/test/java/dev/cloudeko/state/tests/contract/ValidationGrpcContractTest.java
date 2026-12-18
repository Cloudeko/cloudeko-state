package dev.cloudeko.state.tests.contract;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.protobuf.Duration;
import com.google.protobuf.Empty;
import com.google.protobuf.Value;
import com.google.protobuf.util.Durations;
import dev.cloudeko.state.api.v1.Condition;
import dev.cloudeko.state.api.v1.ConnectRequest;
import dev.cloudeko.state.api.v1.Connection;
import dev.cloudeko.state.api.v1.DeleteEntriesRequest;
import dev.cloudeko.state.api.v1.DeleteEntryRequest;
import dev.cloudeko.state.api.v1.Entry;
import dev.cloudeko.state.api.v1.GetEntryRequest;
import dev.cloudeko.state.api.v1.ListEntriesRequest;
import dev.cloudeko.state.api.v1.ListEntriesResponse;
import dev.cloudeko.state.api.v1.SetEntryRequest;
import dev.cloudeko.state.api.v1.StateServiceGrpcClient;
import io.vertx.grpc.common.GrpcStatus;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

public abstract class ValidationGrpcContractTest extends GrpcContractTest {

  private static final Value VALUE = Value.newBuilder().setStringValue("cart").build();
  private static final String LONG_STORE_NAME = "a234567890123456789012345678901234567890123456789012345678901234";
  private static final String LONGEST_STORE_NAME = "a23456789012345678901234567890123456789012345678901234567890123";

  private SetEntryRequest.Builder set(String key) {
    return SetEntryRequest.newBuilder().setKey(key).setValue(VALUE);
  }

  @Nested
  class Connect {

    @ParameterizedTest
    @ValueSource(strings = { "", "Orders", "1orders", "-orders", "order_s", "order s", LONG_STORE_NAME })
    void refusesAStoreName(String store) {
      ConnectRequest request = connectRequest().setStore(store).build();

      Throwable failure = fail(StateServiceGrpcClient.Connect, request, null);

      assertFailure(failure, GrpcStatus.INVALID_ARGUMENT, "'store'");
    }

    @ParameterizedTest
    @ValueSource(strings = { "a", "orders-2", LONGEST_STORE_NAME })
    void takesAStoreName(String store) throws TimeoutException {
      Connection connection = connect(connectRequest().setStore(store));

      assertThat(connection.getStore()).isEqualTo(store);
    }

    @Test
    void refusesARequestWithoutADriver() {
      ConnectRequest request = ConnectRequest.newBuilder().setStore("orders").build();

      Throwable failure = fail(StateServiceGrpcClient.Connect, request, null);

      assertFailure(failure, GrpcStatus.INVALID_ARGUMENT, "'driver'");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
        9  | 999999999
        86400 | 1
        -10 | 0
        """)
    void refusesAnIdleTimeoutOutOfRange(long seconds, int nanos) {
      Duration idleTimeout = Duration.newBuilder().setSeconds(seconds).setNanos(nanos).build();
      ConnectRequest request = connectRequest().setIdleTimeout(idleTimeout).build();

      Throwable failure = fail(StateServiceGrpcClient.Connect, request, null);

      assertFailure(failure, GrpcStatus.INVALID_ARGUMENT, "'idle_timeout'");
    }

    @ParameterizedTest
    @ValueSource(longs = { 10, 86400 })
    void takesAnIdleTimeoutAtItsLimits(long seconds) throws TimeoutException {
      Connection connection = connect(connectRequest().setIdleTimeout(Durations.fromSeconds(seconds)));

      assertThat(connection.getToken()).isNotEmpty();
    }
  }

  @Nested
  class Keys {

    @ParameterizedTest
    @ValueSource(strings = { "", "/", "/anne", "anne/", "anne//7", "//" })
    void refusesAKey(String key) throws TimeoutException {
      String token = connect();
      GetEntryRequest get = GetEntryRequest.newBuilder().setKey(key).build();
      DeleteEntryRequest delete = DeleteEntryRequest.newBuilder().setKey(key).build();

      Throwable setFailure = fail(StateServiceGrpcClient.SetEntry, set(key).build(), token);
      Throwable getFailure = fail(StateServiceGrpcClient.GetEntry, get, token);
      Throwable deleteFailure = fail(StateServiceGrpcClient.DeleteEntry, delete, token);

      assertFailure(setFailure, GrpcStatus.INVALID_ARGUMENT, "'key'");
      assertFailure(getFailure, GrpcStatus.INVALID_ARGUMENT, "'key'");
      assertFailure(deleteFailure, GrpcStatus.INVALID_ARGUMENT, "'key'");
    }

    @Test
    void refusesAKeyOfMoreThan1024Bytes() throws TimeoutException {
      String token = connect();

      Throwable failure = fail(StateServiceGrpcClient.SetEntry, set("ä".repeat(512) + "a").build(), token);

      assertFailure(failure, GrpcStatus.INVALID_ARGUMENT, "'key'");
    }

    @ParameterizedTest
    @ValueSource(strings = { "a", "anne/7", "a/b/c/d", "ä/ö/ü", "key with spaces", "a.b:c" })
    void takesAKey(String key) throws TimeoutException {
      String token = connect();

      Entry entry = send(StateServiceGrpcClient.SetEntry, set(key).build(), token);

      assertThat(entry.getKey()).isEqualTo(key);
    }

    @Test
    void takesAKeyOf1024Bytes() throws TimeoutException {
      String token = connect();
      String key = "k".repeat(1024);
      GetEntryRequest get = GetEntryRequest.newBuilder().setKey(key).build();

      Entry entry = send(StateServiceGrpcClient.SetEntry, set(key).build(), token);
      Entry stored = send(StateServiceGrpcClient.GetEntry, get, token);

      assertThat(stored.getEtag()).isEqualTo(entry.getEtag());
    }
  }

  @Nested
  class Prefixes {

    @ParameterizedTest
    @ValueSource(strings = { "anne", "/", "/anne/", "anne//", "anne/7" })
    void refusesAPrefix(String prefix) throws TimeoutException {
      String token = connect();
      ListEntriesRequest list = ListEntriesRequest.newBuilder().setPrefix(prefix).build();
      DeleteEntriesRequest delete = DeleteEntriesRequest.newBuilder().setPrefix(prefix).build();

      Throwable listFailure = fail(StateServiceGrpcClient.ListEntries, list, token);
      Throwable deleteFailure = fail(StateServiceGrpcClient.DeleteEntries, delete, token);

      assertFailure(listFailure, GrpcStatus.INVALID_ARGUMENT, "'prefix'");
      assertFailure(deleteFailure, GrpcStatus.INVALID_ARGUMENT, "'prefix'");
    }

    @ParameterizedTest
    @ValueSource(strings = { "", "anne/", "anne/7/" })
    void takesAPrefix(String prefix) throws TimeoutException {
      String token = connect();
      ListEntriesRequest list = ListEntriesRequest.newBuilder().setPrefix(prefix).build();

      ListEntriesResponse page = send(StateServiceGrpcClient.ListEntries, list, token);

      assertThat(page.getEntriesList()).isEmpty();
      assertThat(page.getNextPageToken()).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(ints = { -1, 1001 })
    void refusesAPageSize(int size) throws TimeoutException {
      String token = connect();
      ListEntriesRequest list = ListEntriesRequest.newBuilder().setPageSize(size).build();

      Throwable failure = fail(StateServiceGrpcClient.ListEntries, list, token);

      assertFailure(failure, GrpcStatus.INVALID_ARGUMENT, "'page_size'");
    }

    @ParameterizedTest
    @ValueSource(strings = { "not a token", "YW5uZS83", "Lw" })
    void refusesAPageTokenOfAnotherPrefix(String pageToken) throws TimeoutException {
      String token = connect();
      ListEntriesRequest list = ListEntriesRequest.newBuilder().setPrefix("bob/").setPageToken(pageToken).build();

      Throwable failure = fail(StateServiceGrpcClient.ListEntries, list, token);

      assertFailure(failure, GrpcStatus.INVALID_ARGUMENT, "'page_token'");
    }
  }

  @Nested
  class Values {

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
}
