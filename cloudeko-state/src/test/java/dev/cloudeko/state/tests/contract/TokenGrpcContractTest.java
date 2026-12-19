package dev.cloudeko.state.tests.contract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.google.protobuf.Empty;
import com.google.protobuf.Value;
import com.google.protobuf.util.Durations;
import com.google.protobuf.util.Timestamps;
import dev.cloudeko.state.api.v1.Connection;
import dev.cloudeko.state.api.v1.DisconnectRequest;
import dev.cloudeko.state.api.v1.GetEntryRequest;
import dev.cloudeko.state.api.v1.GetStatusRequest;
import dev.cloudeko.state.api.v1.GetStatusResponse;
import dev.cloudeko.state.api.v1.ListEntriesRequest;
import dev.cloudeko.state.api.v1.SetEntryRequest;
import dev.cloudeko.state.api.v1.StateServiceGrpcClient;
import io.vertx.grpc.common.GrpcStatus;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

public abstract class TokenGrpcContractTest extends GrpcContractTest {

  private static final Value VALUE = Value.newBuilder().setStringValue("cart").build();
  private static final SetEntryRequest SET = SetEntryRequest.newBuilder().setKey("anne/7").setValue(VALUE).build();
  private static final GetEntryRequest GET = GetEntryRequest.newBuilder().setKey("anne/7").build();
  private static final DisconnectRequest DISCONNECT = DisconnectRequest.getDefaultInstance();
  private static final ListEntriesRequest LIST = ListEntriesRequest.getDefaultInstance();

  @Nested
  class Connect {

    @Test
    void returnsATokenOf32RandomBytes() throws TimeoutException {
      String store = newStoreName();

      Connection connection = connect(connectRequest().setStore(store));
      Connection otherConnection = connect(connectRequest().setStore(store));

      assertThat(connection.getToken()).matches("[A-Za-z0-9_-]{43}").isNotEqualTo(otherConnection.getToken());
      assertThat(connection.getStore()).isEqualTo(store);
    }

    @Test
    void expiresAfter15MinutesWithoutAnIdleTimeout() throws TimeoutException {
      Connection connection = connect(connectRequest());

      Instant expireTime = Instant.ofEpochMilli(Timestamps.toMillis(connection.getExpireTime()));

      Instant expected = Instant.now().plus(15, ChronoUnit.MINUTES);
      assertThat(expireTime).isCloseTo(expected, within(1, ChronoUnit.MINUTES));
    }

    @Test
    void expiresAfterItsIdleTimeout() throws TimeoutException {
      Connection connection = connect(connectRequest().setIdleTimeout(Durations.fromSeconds(10)));

      Instant expireTime = Instant.ofEpochMilli(Timestamps.toMillis(connection.getExpireTime()));

      Instant expected = Instant.now().plus(10, ChronoUnit.SECONDS);
      assertThat(expireTime).isCloseTo(expected, within(5, ChronoUnit.SECONDS));
    }

    @Test
    void sharesOneBackendBetweenConnections() throws TimeoutException {
      String token = connect();
      connect();

      GetStatusResponse status = status(token);

      assertThat(status.getConnectionCount()).isEqualTo(2);
      assertThat(status.getBackendCount()).isEqualTo(1);
      assertThat(status.getVersion()).isNotEmpty();
    }
  }

  @Nested
  class Disconnect {

    @Test
    void returnsEmpty() throws TimeoutException {
      String token = connect();

      Empty response = send(StateServiceGrpcClient.Disconnect, DISCONNECT, token);

      assertThat(response).isEqualTo(Empty.getDefaultInstance());
    }

    @Test
    void endsTheConnection() throws TimeoutException {
      String token = connect();

      send(StateServiceGrpcClient.Disconnect, DISCONNECT, token);

      Throwable failure = fail(StateServiceGrpcClient.GetEntry, GET, token);
      assertFailure(failure, GrpcStatus.UNAUTHENTICATED, "connect again");
    }

    @Test
    void keepsTheBackendForTheOtherConnections() throws TimeoutException {
      String token = connect();
      String otherToken = connect();

      send(StateServiceGrpcClient.Disconnect, DISCONNECT, token);
      GetStatusResponse status = status(otherToken);

      assertThat(status.getConnectionCount()).isEqualTo(1);
      assertThat(status.getBackendCount()).isEqualTo(1);
    }

    @Test
    void failsTheSecondTime() throws TimeoutException {
      String token = connect();
      send(StateServiceGrpcClient.Disconnect, DISCONNECT, token);

      Throwable failure = fail(StateServiceGrpcClient.Disconnect, DISCONNECT, token);

      assertFailure(failure, GrpcStatus.UNAUTHENTICATED, "");
    }
  }

  @Nested
  class Unauthenticated {

    @Test
    void refusesGetStatusWithoutAToken() {
      Throwable failure = fail(StateServiceGrpcClient.GetStatus, GetStatusRequest.getDefaultInstance(), null);

      assertFailure(failure, GrpcStatus.UNAUTHENTICATED, "Authorization");
    }

    @Test
    void refusesACallWithoutAToken() {
      Throwable failure = fail(StateServiceGrpcClient.GetEntry, GET, null);

      assertFailure(failure, GrpcStatus.UNAUTHENTICATED, "Authorization");
    }

    @ParameterizedTest
    @ValueSource(strings = { "Basic YW5uZTpzZWNyZXQ=", "Bearer", "Bearer ", "token" })
    void refusesAHeaderThatIsNotABearerToken(String authorization) {
      Throwable failure = failAuthorization(StateServiceGrpcClient.ListEntries, LIST, authorization);

      assertFailure(failure, GrpcStatus.UNAUTHENTICATED, "");
    }

    @Test
    void acceptsTheSchemeInLowerCase() throws TimeoutException {
      String token = connect();

      Throwable failure = failAuthorization(StateServiceGrpcClient.GetEntry, GET, "bearer " + token);

      assertFailure(failure, GrpcStatus.NOT_FOUND, "'anne/7'");
    }

    @Test
    void refusesATokenThatWasNeverGiven() {
      Throwable failure = fail(StateServiceGrpcClient.ListEntries, LIST, "A".repeat(43));

      assertFailure(failure, GrpcStatus.UNAUTHENTICATED, "");
    }

    @Test
    void refusesATokenFromBeforeARestart() throws TimeoutException {
      String token = connect();

      restart();

      assertFailure(fail(StateServiceGrpcClient.SetEntry, SET, token), GrpcStatus.UNAUTHENTICATED, "");
    }

    @Test
    void writesNothing() throws TimeoutException {
      String token = connect();

      fail(StateServiceGrpcClient.SetEntry, SET, null);

      assertFailure(fail(StateServiceGrpcClient.GetEntry, GET, token), GrpcStatus.NOT_FOUND, "");
    }
  }
}
