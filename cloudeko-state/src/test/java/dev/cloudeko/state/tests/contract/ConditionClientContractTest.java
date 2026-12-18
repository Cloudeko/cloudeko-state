package dev.cloudeko.state.tests.contract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import dev.cloudeko.state.client.DeleteOptions;
import dev.cloudeko.state.client.SetOptions;
import dev.cloudeko.state.client.StateEntry;
import dev.cloudeko.state.client.StateException;
import dev.cloudeko.state.client.StateStore;
import io.vertx.core.Future;
import io.vertx.grpc.common.GrpcStatus;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeoutException;
import java.util.stream.Stream;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

public abstract class ConditionClientContractTest extends ClientContractTest {

  private void assertAborted(Future<?> write) {
    Throwable failure = catchThrowable(() -> write.await(TIMEOUT));

    assertThat(failure).isInstanceOf(StateException.class).hasMessageContaining("'anne/7'");
    assertThat(((StateException) failure).getStatus()).isEqualTo(GrpcStatus.ABORTED);
  }

  @Nested
  class IfAbsent {

    @Test
    void writesAKeyWithoutEntry() throws TimeoutException {
      StateStore store = connect();

      store.set("anne/7", "first", new SetOptions().setIfAbsent(true)).await(TIMEOUT);

      assertThat(store.get("anne/7").await(TIMEOUT).getValue()).isEqualTo("first");
    }

    @Test
    void refusesAKeyWithAnEntry() throws TimeoutException {
      StateStore store = connect();
      store.set("anne/7", "first").await(TIMEOUT);

      assertAborted(store.set("anne/7", "second", new SetOptions().setIfAbsent(true)));

      assertThat(store.get("anne/7").await(TIMEOUT).getValue()).isEqualTo("first");
    }

    @Test
    void writesAKeyWhoseEntryWasDeleted() throws TimeoutException {
      StateStore store = connect();
      store.set("anne/7", "first").await(TIMEOUT);
      store.delete("anne/7").await(TIMEOUT);

      store.set("anne/7", "second", new SetOptions().setIfAbsent(true)).await(TIMEOUT);

      assertThat(store.get("anne/7").await(TIMEOUT).getValue()).isEqualTo("second");
    }

    @Test
    void cannotBeSetWithAnEtag() throws TimeoutException {
      StateStore store = connect();

      SetOptions options = new SetOptions().setIfAbsent(true).setEtag("1");

      Throwable failure = catchThrowable(() -> store.set("anne/7", "first", options).await(TIMEOUT));

      assertThat(failure).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("'ifAbsent'");
    }
  }

  @Nested
  class Etag {

    @Test
    void writesAnEntryWithTheEtag() throws TimeoutException {
      StateStore store = connect();
      StateEntry entry = store.set("anne/7", "first").await(TIMEOUT);

      SetOptions options = new SetOptions().setEtag(entry.getEtag());

      StateEntry replacement = store.set("anne/7", "second", options).await(TIMEOUT);

      assertThat(replacement.getEtag()).isNotEqualTo(entry.getEtag());
      assertThat(store.get("anne/7").await(TIMEOUT).getValue()).isEqualTo("second");
    }

    @Test
    void refusesAnEntryWithAnotherEtag() throws TimeoutException {
      StateStore store = connect();
      StateEntry entry = store.set("anne/7", "first").await(TIMEOUT);
      store.set("anne/7", "second").await(TIMEOUT);

      assertAborted(store.set("anne/7", "third", new SetOptions().setEtag(entry.getEtag())));

      assertThat(store.get("anne/7").await(TIMEOUT).getValue()).isEqualTo("second");
    }

    @Test
    void refusesAKeyWithoutEntry() throws TimeoutException {
      StateStore store = connect();

      assertAborted(store.set("anne/7", "first", new SetOptions().setEtag("1")));

      assertThat(store.get("anne/7").await(TIMEOUT)).isNull();
    }

    @Test
    void isNotGivenAgainAfterADelete() throws TimeoutException {
      StateStore store = connect();
      StateEntry entry = store.set("anne/7", "first").await(TIMEOUT);
      store.delete("anne/7").await(TIMEOUT);

      StateEntry replacement = store.set("anne/7", "second").await(TIMEOUT);

      assertThat(replacement.getEtag()).isNotEqualTo(entry.getEtag());
      assertAborted(store.set("anne/7", "third", new SetOptions().setEtag(entry.getEtag())));
    }

    @Test
    void letsExactlyOneOfManyWritesWithTheSameEtagSucceed() throws TimeoutException {
      StateStore store = connect();
      String etag = store.set("anne/7", "first").await(TIMEOUT).getEtag();

      SetOptions options = new SetOptions().setEtag(etag);
      List<Future<StateEntry>> writes = new ArrayList<>();

      for (int index = 0; index < 20; index++) {
        writes.add(store.set("anne/7", "write " + index, options));
      }
      Future.join(writes).otherwiseEmpty().await(TIMEOUT);

      Stream<Throwable> failures = writes.stream().filter(Future::failed).map(Future::cause);
      List<GrpcStatus> statuses = failures.map(StateException.class::cast).map(StateException::getStatus).toList();
      assertThat(writes).filteredOn(Future::succeeded).hasSize(1);
      assertThat(statuses).hasSize(19).containsOnly(GrpcStatus.ABORTED);
    }
  }

  @Nested
  class Delete {

    @Test
    void deletesAnEntryWithTheEtag() throws TimeoutException {
      StateStore store = connect();
      StateEntry entry = store.set("anne/7", "first").await(TIMEOUT);

      boolean isDeleted = store.delete("anne/7", new DeleteOptions().setEtag(entry.getEtag())).await(TIMEOUT);

      assertThat(isDeleted).as("deleted").isTrue();
      assertThat(store.get("anne/7").await(TIMEOUT)).isNull();
    }

    @Test
    void keepsAnEntryWithAnotherEtag() throws TimeoutException {
      StateStore store = connect();
      StateEntry entry = store.set("anne/7", "first").await(TIMEOUT);
      store.set("anne/7", "second").await(TIMEOUT);

      assertAborted(store.delete("anne/7", new DeleteOptions().setEtag(entry.getEtag())));

      assertThat(store.get("anne/7").await(TIMEOUT).getValue()).isEqualTo("second");
    }

    @Test
    void refusesAnEtagForAKeyWithoutEntry() throws TimeoutException {
      StateStore store = connect();

      assertAborted(store.delete("anne/7", new DeleteOptions().setEtag("1")));
    }
  }

  @Test
  void refusesAnEmptyEtagInTheOptions() {
    Throwable failure = catchThrowable(() -> new SetOptions().setEtag(""));

    assertThat(failure).isInstanceOf(IllegalArgumentException.class).hasMessage("Field 'etag' must not be empty.");
  }
}
