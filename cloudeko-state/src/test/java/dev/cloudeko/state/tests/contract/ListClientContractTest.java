package dev.cloudeko.state.tests.contract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import dev.cloudeko.state.client.StateEntry;
import dev.cloudeko.state.client.StateEntryStream;
import dev.cloudeko.state.client.StateException;
import dev.cloudeko.state.client.StateStore;
import io.vertx.core.Promise;
import io.vertx.grpc.common.GrpcStatus;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

public abstract class ListClientContractTest extends ClientContractTest {

  private static final List<String> KEYS = List.of("anne/7", "anne/10", "anne/7/items", "annex/1", "bob/1", "anne");

  private StateStore storeWithKeys() throws TimeoutException {
    StateStore store = connect();
    for (String key : KEYS) {
      store.set(key, key).await(TIMEOUT);
    }
    return store;
  }

  private List<String> readKeys(StateEntryStream stream) throws TimeoutException {
    List<String> keys = new ArrayList<>();
    Promise<List<String>> promise = Promise.promise();
    stream.exceptionHandler(promise::fail).endHandler(_ -> promise.complete(keys));
    stream.handler(entry -> keys.add(entry.getKey()));
    return promise.future().await(TIMEOUT);
  }

  @Nested
  class Listing {

    @Test
    void readsTheEntriesUnderAPrefixInKeyOrder() throws TimeoutException {
      StateStore store = storeWithKeys();

      assertThat(readKeys(store.list("anne/"))).containsExactly("anne/10", "anne/7", "anne/7/items");
    }

    @Test
    void readsEveryEntryOfTheStoreForAnEmptyPrefix() throws TimeoutException {
      StateStore store = storeWithKeys();

      List<String> keys = readKeys(store.list(""));

      assertThat(keys).containsExactly("anne", "anne/10", "anne/7", "anne/7/items", "annex/1", "bob/1");
    }

    @Test
    void takesGlobCharactersOfAPrefixAsThemselves() throws TimeoutException {
      StateStore store = connect();
      for (String key : List.of("a*/1", "ab/1", "a?/1", "a[b]/1", "a\\/1")) {
        store.set(key, key).await(TIMEOUT);
      }

      assertThat(readKeys(store.list("a*/"))).containsExactly("a*/1");
      assertThat(readKeys(store.list("a[b]/"))).containsExactly("a[b]/1");
      assertThat(readKeys(store.list("a\\/"))).containsExactly("a\\/1");
    }

    @Test
    void readsNothingOfAnotherStore() throws TimeoutException {
      storeWithKeys();
      StateStore otherStore = connect();

      assertThat(readKeys(otherStore.list(""))).isEmpty();
    }

    @Test
    void readsEveryPage() throws TimeoutException {
      StateStore store = connect();
      for (int index = 0; index < 250; index++) {
        store.set("item/" + String.format("%03d", index), index * 1.0).await(TIMEOUT);
      }

      List<String> keys = readKeys(store.list("item/"));

      assertThat(keys).hasSize(250).startsWith("item/000").endsWith("item/249").isSorted();
    }

    @Test
    void deliversOnlyWhatItIsAskedFor() throws TimeoutException {
      StateStore store = storeWithKeys();
      List<StateEntry> entries = new ArrayList<>();
      Promise<Void> arrival = Promise.promise();
      StateEntryStream stream = store.list("anne/").pause();
      stream.handler(entry -> {
        entries.add(entry);
        arrival.tryComplete();
      });

      stream.fetch(1);
      arrival.future().await(TIMEOUT);

      assertThat(entries).extracting(StateEntry::getKey).containsExactly("anne/10");
    }

    @Test
    void failsForAPrefixThatIsNotAPrefix() throws TimeoutException {
      StateStore store = connect();

      Throwable failure = catchThrowable(() -> readKeys(store.list("anne")));

      assertThat(failure).isInstanceOf(StateException.class);
      assertThat(((StateException) failure).getStatus()).isEqualTo(GrpcStatus.INVALID_ARGUMENT);
    }
  }

  @Nested
  class DeleteAll {

    @Test
    void deletesTheEntriesUnderAPrefix() throws TimeoutException {
      StateStore store = storeWithKeys();

      long count = store.deleteAll("anne/").await(TIMEOUT);

      assertThat(count).isEqualTo(3);
      assertThat(readKeys(store.list(""))).containsExactly("anne", "annex/1", "bob/1");
    }

    @Test
    void deletesEveryEntryOfTheStoreForAnEmptyPrefix() throws TimeoutException {
      StateStore store = storeWithKeys();
      StateStore otherStore = connect();
      otherStore.set("anne/7", "other").await(TIMEOUT);

      long count = store.deleteAll("").await(TIMEOUT);

      assertThat(count).isEqualTo(KEYS.size());
      assertThat(readKeys(store.list(""))).isEmpty();
      assertThat(readKeys(otherStore.list(""))).containsExactly("anne/7");
    }

    @Test
    void deletesNothingUnderAnEmptyPrefix() throws TimeoutException {
      StateStore store = storeWithKeys();

      assertThat(store.deleteAll("carol/").await(TIMEOUT)).isZero();
    }
  }
}
