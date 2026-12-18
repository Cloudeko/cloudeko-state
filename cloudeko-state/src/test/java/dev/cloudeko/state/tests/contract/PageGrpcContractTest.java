package dev.cloudeko.state.tests.contract;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.protobuf.Value;
import dev.cloudeko.state.api.v1.Entry;
import dev.cloudeko.state.api.v1.ListEntriesRequest;
import dev.cloudeko.state.api.v1.ListEntriesResponse;
import dev.cloudeko.state.api.v1.SetEntryRequest;
import dev.cloudeko.state.api.v1.StateServiceGrpcClient;
import io.vertx.grpc.common.GrpcStatus;
import java.util.List;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

public abstract class PageGrpcContractTest extends GrpcContractTest {

  private String token;

  @BeforeEach
  void writeEntries() throws TimeoutException {
    token = connect();
    for (int index = 0; index < 1005; index++) {
      Value value = Value.newBuilder().setNumberValue(index).build();
      SetEntryRequest request = SetEntryRequest.newBuilder().setKey("item/%04d".formatted(index)).setValue(value).build();
      send(StateServiceGrpcClient.SetEntry, request, token);
    }
  }

  private ListEntriesResponse list(int pageSize, String pageToken) throws TimeoutException {
    ListEntriesRequest.Builder request = ListEntriesRequest.newBuilder().setPrefix("item/").setPageSize(pageSize);
    return send(StateServiceGrpcClient.ListEntries, request.setPageToken(pageToken).build(), token);
  }

  @ParameterizedTest
  @CsvSource(delimiter = '|', textBlock = """
      0    | 100
      1    | 1
      1000 | 1000
      """)
  void answersAPageOfItsSize(int pageSize, int entries) throws TimeoutException {
    ListEntriesResponse page = list(pageSize, "");

    assertThat(page.getEntriesList()).hasSize(entries);
    assertThat(page.getEntries(0).getKey()).isEqualTo("item/0000");
    assertThat(page.getNextPageToken()).isNotEmpty();
  }

  @Test
  void continuesAfterTheLastKeyOfThePageBefore() throws TimeoutException {
    ListEntriesResponse page = list(1000, "");

    ListEntriesResponse nextPage = list(1000, page.getNextPageToken());

    List<String> keys = nextPage.getEntriesList().stream().map(Entry::getKey).toList();
    assertThat(keys).containsExactly("item/1000", "item/1001", "item/1002", "item/1003", "item/1004");
    assertThat(nextPage.getNextPageToken()).isEmpty();
  }

  @Test
  void endsWithoutATokenWhenThePageIsExactlyFull() throws TimeoutException {
    ListEntriesResponse page = list(1000, "");
    ListEntriesResponse nextPage = list(5, page.getNextPageToken());

    assertThat(nextPage.getEntriesList()).hasSize(5);
    assertThat(nextPage.getNextPageToken()).isEmpty();
  }

  @Test
  void refusesATokenOfAnotherPrefix() throws TimeoutException {
    String pageToken = list(1, "").getNextPageToken();

    ListEntriesRequest request = ListEntriesRequest.newBuilder().setPrefix("other/").setPageToken(pageToken).build();

    Throwable failure = fail(StateServiceGrpcClient.ListEntries, request, token);

    assertFailure(failure, GrpcStatus.INVALID_ARGUMENT, "'page_token'");
  }
}
