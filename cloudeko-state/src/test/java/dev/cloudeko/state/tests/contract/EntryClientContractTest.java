package dev.cloudeko.state.tests.contract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.Assertions.within;

import dev.cloudeko.state.client.ConnectOptions;
import dev.cloudeko.state.client.SetOptions;
import dev.cloudeko.state.client.StateEntry;
import dev.cloudeko.state.client.StateException;
import dev.cloudeko.state.client.StateStore;
import io.vertx.core.Future;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
import io.vertx.grpc.common.GrpcStatus;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

public abstract class EntryClientContractTest extends ClientContractTest {

  @Nested
  class Set {

    @Test
    void writesAnEntryThatGetReturns() throws TimeoutException {
      StateStore store = connect();

      StateEntry entry = store.set("anne/7", new JsonObject().put("cart", new JsonArray().add(42.0))).await(TIMEOUT);

      StateEntry storeEntry = store.get("anne/7").await(TIMEOUT);
      assertThat(storeEntry.getKey()).isEqualTo("anne/7");
      assertThat(storeEntry.getValue()).isEqualTo(new JsonObject().put("cart", new JsonArray().add(42.0)));
      assertThat(storeEntry.getEtag()).isNotEmpty().isEqualTo(entry.getEtag());
      assertThat(storeEntry.getExpireTime()).isNull();
    }

    @Test
    void keepsEveryKindOfJsonValue() throws TimeoutException {
      StateStore store = connect();
      JsonObject object = new JsonObject().put("a", 1.0);
      List<Object> values = List.of(object, new JsonArray().add("b"), "text", 4.5, true, false);

      for (Object value : values) {
        store.set("value/" + values.indexOf(value), value).await(TIMEOUT);
      }

      for (Object value : values) {
        assertThat(store.get("value/" + values.indexOf(value)).await(TIMEOUT).getValue()).isEqualTo(value);
      }
    }

    @Test
    void keepsTheJsonValueNull() throws TimeoutException {
      StateStore store = connect();

      store.set("anne/7", null).await(TIMEOUT);

      StateEntry entry = store.get("anne/7").await(TIMEOUT);
      assertThat(entry).isNotNull();
      assertThat(entry.getValue()).isNull();
    }

    @Test
    void changesTheEtagOnEveryWrite() throws TimeoutException {
      StateStore store = connect();

      String etag = store.set("anne/7", 1.0).await(TIMEOUT).getEtag();
      String replacementEtag = store.set("anne/7", 1.0).await(TIMEOUT).getEtag();

      assertThat(replacementEtag).isNotEqualTo(etag);
      assertThat(store.get("anne/7").await(TIMEOUT).getEtag()).isEqualTo(replacementEtag);
    }

    @Test
    void setsTheExpireTimeOfATtl() throws TimeoutException {
      StateStore store = connect();

      StateEntry entry = store.set("anne/7", 1.0, new SetOptions().setTtl(60_000L)).await(TIMEOUT);
      StateEntry storeEntry = store.get("anne/7").await(TIMEOUT);

      assertThat(entry.getExpireTime()).isCloseTo(Instant.now().plusSeconds(60), within(10, ChronoUnit.SECONDS));
      assertThat(storeEntry.getExpireTime()).isCloseTo(entry.getExpireTime(), within(1, ChronoUnit.SECONDS));
    }

    @Test
    void removesTheTtlOfAWriteWithout() throws TimeoutException {
      StateStore store = connect();
      store.set("anne/7", 1.0, new SetOptions().setTtl(60_000L)).await(TIMEOUT);

      store.set("anne/7", 2.0).await(TIMEOUT);

      assertThat(store.get("anne/7").await(TIMEOUT).getExpireTime()).isNull();
    }
  }

  @Nested
  class Get {

    @Test
    void returnsNullForAKeyWithoutEntry() throws TimeoutException {
      StateStore store = connect();

      assertThat(store.get("anne/7").await(TIMEOUT)).isNull();
    }

    @Test
    void readsOnlyItsOwnStore() throws TimeoutException {
      StateStore orders = connect();
      StateStore carts = connect();

      orders.set("anne/7", "order").await(TIMEOUT);

      assertThat(carts.get("anne/7").await(TIMEOUT)).isNull();
    }
  }

  @Nested
  class Delete {

    @Test
    void deletesAnEntry() throws TimeoutException {
      StateStore store = connect();
      store.set("anne/7", 1.0).await(TIMEOUT);

      boolean isDeleted = store.delete("anne/7").await(TIMEOUT);

      assertThat(isDeleted).as("deleted").isTrue();
      assertThat(store.get("anne/7").await(TIMEOUT)).isNull();
    }

    @Test
    void returnsFalseForAKeyWithoutEntry() throws TimeoutException {
      StateStore store = connect();

      assertThat(store.delete("anne/7").await(TIMEOUT)).as("deleted").isFalse();
    }
  }

  @Nested
  class Connection {

    @Test
    void keepsTheEntriesForTheNextConnection() throws TimeoutException {
      StateStore store = client.connect("orders", testBackend().connectOptions()).await(TIMEOUT);
      store.set("anne/7", "order").await(TIMEOUT);
      store.close().await(TIMEOUT);

      StateStore nextStore = client.connect("orders", testBackend().connectOptions()).await(TIMEOUT);

      assertThat(nextStore.get("anne/7").await(TIMEOUT).getValue()).isEqualTo("order");
      nextStore.deleteAll("").await(TIMEOUT);
    }

    @Test
    void connectsAgainAfterARestart() throws TimeoutException {
      StateStore store = connect();
      store.set("anne/7", 1.0).await(TIMEOUT);

      restart();

      assertThat(store.set("anne/7", 2.0).await(TIMEOUT).getValue()).isEqualTo(2.0);
      assertThat(store.get("anne/7").await(TIMEOUT).getValue()).isEqualTo(2.0);
    }

    @Test
    void refusesCallsOnceClosed() throws TimeoutException {
      StateStore store = connect();

      store.close().await(TIMEOUT);

      assertThat(store.get("anne/7").failed()).as("failed").isTrue();
    }

    @Test
    void closesTheClientAfterAConnectThatTheServiceRefused() throws TimeoutException {
      Future<StateStore> refused = client.connect("Orders", testBackend().connectOptions());
      Throwable failure = catchThrowable(() -> refused.await(TIMEOUT));

      Future<Void> closing = client.close();

      assertThat(failure).isInstanceOf(StateException.class);
      assertThat(((StateException) failure).getStatus()).isEqualTo(GrpcStatus.INVALID_ARGUMENT);
      closing.await(TIMEOUT);
      assertThat(closing.succeeded()).as("closed").isTrue();
    }

    @Test
    void closesTheClientAfterAConnectThatTheClientRefused() throws TimeoutException {
      Throwable failure = catchThrowable(() -> client.connect("orders", new ConnectOptions()).await(TIMEOUT));

      Future<Void> closing = client.close();

      assertThat(failure).isInstanceOf(IllegalArgumentException.class).hasMessage("Field 'driver' is missing.");
      closing.await(TIMEOUT);
      assertThat(closing.succeeded()).as("closed").isTrue();
    }
  }
}
