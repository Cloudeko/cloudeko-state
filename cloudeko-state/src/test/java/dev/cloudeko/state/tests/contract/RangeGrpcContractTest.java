package dev.cloudeko.state.tests.contract;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.protobuf.Duration;
import com.google.protobuf.Value;
import dev.cloudeko.state.api.v1.DeleteEntriesRequest;
import dev.cloudeko.state.api.v1.DeleteEntriesResponse;
import dev.cloudeko.state.api.v1.Entry;
import dev.cloudeko.state.api.v1.ListEntriesRequest;
import dev.cloudeko.state.api.v1.ListEntriesResponse;
import dev.cloudeko.state.api.v1.SetEntryRequest;
import dev.cloudeko.state.api.v1.StateServiceGrpcClient;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public abstract class RangeGrpcContractTest extends GrpcContractTest {

  private static final List<String> KEYS_IN_ORDER = List.of("order/Z", "order/z", "order/é", "order/～",
      "order/😀");
  private static final Duration EXPIRED = Duration.newBuilder().setNanos(1).build();

  private String token;

  @BeforeEach
  void connectToAStore() throws TimeoutException {
    token = connect();
  }

  private void set(String key, Duration ttl) throws TimeoutException {
    SetEntryRequest.Builder request = SetEntryRequest.newBuilder().setKey(key).setValue(Value.newBuilder()
        .setStringValue(key));
    if (ttl != null) {
      request.setTtl(ttl);
    }
    send(StateServiceGrpcClient.SetEntry, request.build(), token);
  }

  private ListEntriesResponse list(String prefix, int pageSize, String pageToken) throws TimeoutException {
    ListEntriesRequest.Builder request = ListEntriesRequest.newBuilder().setPrefix(prefix).setPageSize(pageSize);
    return send(StateServiceGrpcClient.ListEntries, request.setPageToken(pageToken).build(), token);
  }

  private List<String> keys(ListEntriesResponse page) {
    return page.getEntriesList().stream().map(Entry::getKey).toList();
  }

  @Test
  void listsKeysInTheOrderOfTheirUtf8Bytes() throws TimeoutException {
    for (String key : KEYS_IN_ORDER.reversed()) {
      set(key, null);
    }

    ListEntriesResponse page = list("order/", 0, "");

    assertThat(keys(page)).containsExactlyElementsOf(KEYS_IN_ORDER);
  }

  @Test
  void pagesThroughKeysInTheOrderOfTheirUtf8Bytes() throws TimeoutException {
    for (String key : KEYS_IN_ORDER.reversed()) {
      set(key, null);
    }
    List<String> keys = new ArrayList<>();
    ListEntriesResponse page = list("order/", 2, "");
    keys.addAll(keys(page));
    page = list("order/", 2, page.getNextPageToken());
    keys.addAll(keys(page));
    page = list("order/", 2, page.getNextPageToken());
    keys.addAll(keys(page));

    assertThat(keys).containsExactlyElementsOf(KEYS_IN_ORDER);
    assertThat(page.getNextPageToken()).isEmpty();
  }

  @Test
  void listsNoKeyThatOnlyStartsLikeThePrefix() throws TimeoutException {
    for (String key : List.of("a", "a.b", "a0", "a/1", "a/b/c")) {
      set(key, null);
    }

    ListEntriesResponse page = list("a/", 0, "");

    assertThat(keys(page)).containsExactly("a/1", "a/b/c");
  }

  @Test
  void deletesNoKeyThatOnlyStartsLikeThePrefix() throws TimeoutException {
    for (String key : List.of("a", "a.b", "a0", "a/1", "a/b/c")) {
      set(key, null);
    }

    DeleteEntriesRequest request = DeleteEntriesRequest.newBuilder().setPrefix("a/").build();
    DeleteEntriesResponse response = send(StateServiceGrpcClient.DeleteEntries, request, token);

    assertThat(response.getDeleted()).isEqualTo(2);
    assertThat(keys(list("", 0, ""))).containsExactly("a", "a.b", "a0");
  }

  @Test
  void skipsExpiredEntriesWithinAndBetweenPages() throws TimeoutException {
    set("page/1", null);
    set("page/2", EXPIRED);
    set("page/3", EXPIRED);
    set("page/4", null);
    set("page/5", EXPIRED);
    set("page/6", null);

    ListEntriesResponse page = list("page/", 2, "");
    ListEntriesResponse nextPage = list("page/", 2, page.getNextPageToken());

    assertThat(keys(page)).containsExactly("page/1", "page/4");
    assertThat(keys(nextPage)).containsExactly("page/6");
    assertThat(nextPage.getNextPageToken()).isEmpty();
  }

  @Test
  void endsWithoutATokenWhenOnlyExpiredEntriesFollow() throws TimeoutException {
    set("page/1", null);
    set("page/2", null);
    set("page/3", EXPIRED);
    set("page/4", EXPIRED);

    ListEntriesResponse page = list("page/", 2, "");

    assertThat(keys(page)).containsExactly("page/1", "page/2");
    assertThat(page.getNextPageToken()).isEmpty();
  }

  @Test
  void listsAnEntryWrittenAgainAfterItExpired() throws TimeoutException {
    set("page/1", EXPIRED);
    list("page/", 0, "");

    set("page/1", null);

    assertThat(keys(list("page/", 0, ""))).containsExactly("page/1");
  }

  @Test
  void countsOnlyLiveEntriesOfADeleteOfManyBatches() throws TimeoutException {
    for (int index = 0; index < 1005; index++) {
      set("batch/%04d".formatted(index), index % 5 == 0 ? EXPIRED : null);
    }

    DeleteEntriesRequest request = DeleteEntriesRequest.newBuilder().setPrefix("batch/").build();
    DeleteEntriesResponse response = send(StateServiceGrpcClient.DeleteEntries, request, token);

    assertThat(response.getDeleted()).isEqualTo(804);
    assertThat(keys(list("batch/", 0, ""))).isEmpty();
  }
}
