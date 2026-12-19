package dev.cloudeko.state.tests.connection;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.Assertions.within;

import com.google.protobuf.util.Timestamps;
import dev.cloudeko.state.connection.impl.BackendReferenceImpl;
import dev.cloudeko.state.connection.internal.BackendReference;
import dev.cloudeko.state.connection.internal.Connection;
import dev.cloudeko.state.driver.BackendSpecification;
import dev.cloudeko.state.driver.Credentials;
import dev.cloudeko.state.tests.TestDriver;
import dev.cloudeko.state.tests.VertxTest;
import io.vertx.core.Context;
import io.vertx.core.Future;
import io.vertx.core.Promise;
import io.vertx.grpc.common.GrpcStatus;
import io.vertx.grpc.server.StatusException;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class BackendReferenceTest extends VertxTest {

  private static final Duration IDLE_TIMEOUT = Duration.ofMinutes(15);

  private final TestDriver driver = new TestDriver();
  private final AtomicInteger closeHandlerCount = new AtomicInteger();
  private Context context;

  @BeforeEach
  void createContext() {
    context = vertx.getOrCreateContext();
  }

  private <Value> Value onContext(Supplier<Future<Value>> action) throws TimeoutException {
    Promise<Value> promise = Promise.promise();
    context.runOnContext(_ -> {
      try {
        action.get().onComplete(promise);
      } catch (RuntimeException failure) {
        promise.fail(failure);
      }
    });
    return promise.future().await(TIMEOUT);
  }

  private BackendReference create(BackendSpecification specification) throws TimeoutException {
    return onContext(() -> {
      BackendReference backend = new BackendReferenceImpl(context, specification);
      return Future.succeededFuture(backend.closeHandler(_ -> closeHandlerCount.incrementAndGet()));
    });
  }

  private BackendReference create() throws TimeoutException {
    return create(driver.specification("test://db/orders", new Credentials("anne", "made-up-secret")));
  }

  private Connection connect(BackendReference backend, Duration idleTimeout) throws TimeoutException {
    return onContext(() -> backend.connect("orders", idleTimeout));
  }

  private Connection find(BackendReference backend, String token) throws TimeoutException {
    return onContext(() -> Future.succeededFuture(backend.findConnection(token)));
  }

  private boolean isLive(BackendReference backend, Connection connection) throws TimeoutException {
    return find(backend, connection.getToken()) != null;
  }

  private void restartIdleTimer(Connection connection) throws TimeoutException {
    onContext(() -> {
      connection.restartIdleTimer();
      return Future.succeededFuture();
    });
  }

  private Instant expireTime(Connection connection) {
    return Instant.ofEpochMilli(Timestamps.toMillis(connection.toProtobuf().getExpireTime()));
  }

  @Nested
  class Connect {

    @Test
    void givesEachConnectionItsOwnToken() throws TimeoutException {
      BackendReference backend = create();

      Connection connection = connect(backend, IDLE_TIMEOUT);
      Connection otherConnection = connect(backend, IDLE_TIMEOUT);

      assertThat(connection.getToken()).isNotEqualTo(otherConnection.getToken()).matches("[A-Za-z0-9_-]{43}");
      assertThat(connection.toProtobuf().getStore()).isEqualTo("orders");
      assertThat(expireTime(connection)).isCloseTo(Instant.now().plus(IDLE_TIMEOUT), within(1, ChronoUnit.MINUTES));
    }

    @Test
    void opensTheBackendOnceForEveryConnection() throws TimeoutException {
      BackendReference backend = create();

      connect(backend, IDLE_TIMEOUT);
      connect(backend, IDLE_TIMEOUT);

      assertThat(driver.getConnectCount()).isEqualTo(1);
      assertThat(backend.getConnectionCount()).isEqualTo(2);
    }

    @Test
    void findsAConnectionByItsToken() throws TimeoutException {
      BackendReference backend = create();
      Connection connection = connect(backend, IDLE_TIMEOUT);

      assertThat(find(backend, connection.getToken())).isSameAs(connection);
    }

    @Test
    void findsNoConnectionForATokenItNeverGave() throws TimeoutException {
      BackendReference backend = create();
      connect(backend, IDLE_TIMEOUT);

      assertThat(find(backend, "not-a-token")).isNull();
    }

    @Test
    void failsWhenTheBackendCannotBeReached() throws TimeoutException {
      BackendReference backend = create(driver.specification(TestDriver.UNREACHABLE_URL, new Credentials(null, null)));

      Throwable failure = catchThrowable(() -> connect(backend, IDLE_TIMEOUT));

      assertThat(failure).isInstanceOf(StatusException.class);
      assertThat(((StatusException) failure).status()).isEqualTo(GrpcStatus.UNAVAILABLE);
      assertThat(((StatusException) failure).message()).isEqualTo("Database 'test://unreachable' cannot be used.");
      assertThat(closeHandlerCount).hasValue(1);
      assertThat(backend.getConnectionCount()).isZero();
    }

    @Test
    void failsWhenTheBackendRefusesTheCredentials() throws TimeoutException {
      Credentials credentials = new Credentials("anne", TestDriver.WRONG_PASSWORD);
      BackendReference backend = create(driver.specification("test://db/orders", credentials));

      Throwable failure = catchThrowable(() -> connect(backend, IDLE_TIMEOUT));

      assertThat(failure).isInstanceOf(StatusException.class);
      assertThat(((StatusException) failure).status()).isEqualTo(GrpcStatus.PERMISSION_DENIED);
      assertThat(((StatusException) failure).message()).doesNotContain(TestDriver.WRONG_PASSWORD);
      assertThat(closeHandlerCount).hasValue(1);
    }
  }

  @Nested
  class Close {

    @Test
    void endsTheConnection() throws TimeoutException {
      BackendReference backend = create();
      Connection connection = connect(backend, IDLE_TIMEOUT);
      connect(backend, IDLE_TIMEOUT);

      onContext(connection::close);

      assertThat(isLive(backend, connection)).as("live").isFalse();
      assertThat(backend.getConnectionCount()).isEqualTo(1);
    }

    @Test
    void completesTheEndOfTheConnection() throws TimeoutException {
      BackendReference backend = create();
      Connection connection = connect(backend, IDLE_TIMEOUT);
      Connection otherConnection = connect(backend, IDLE_TIMEOUT);

      onContext(connection::close);

      assertThat(connection.getEnd().succeeded()).as("ended").isTrue();
      assertThat(otherConnection.getEnd().isComplete()).as("other ended").isFalse();
    }

    @Test
    void keepsTheBackendWhileAConnectionUsesIt() throws TimeoutException {
      BackendReference backend = create();
      Connection connection = connect(backend, IDLE_TIMEOUT);
      connect(backend, IDLE_TIMEOUT);

      onContext(connection::close);

      assertThat(driver.getCloseCount()).isZero();
      assertThat(closeHandlerCount).hasValue(0);
    }

    @Test
    void closesTheBackendWithItsLastConnection() throws TimeoutException {
      BackendReference backend = create();
      Connection connection = connect(backend, IDLE_TIMEOUT);
      Connection lastConnection = connect(backend, IDLE_TIMEOUT);

      onContext(connection::close);
      onContext(lastConnection::close);

      assertThat(driver.getCloseCount()).isEqualTo(1);
      assertThat(closeHandlerCount).hasValue(1);
    }

    @Test
    void changesNothingTheSecondTime() throws TimeoutException {
      BackendReference backend = create();
      Connection connection = connect(backend, IDLE_TIMEOUT);
      connect(backend, IDLE_TIMEOUT);

      onContext(connection::close);
      onContext(connection::close);

      assertThat(backend.getConnectionCount()).isEqualTo(1);
      assertThat(driver.getCloseCount()).isZero();
    }

    @Test
    void endsEveryConnectionAndClosesTheBackendWhenTheReferenceCloses() throws TimeoutException {
      BackendReference backend = create();
      Connection connection = connect(backend, IDLE_TIMEOUT);
      connect(backend, IDLE_TIMEOUT);

      onContext(backend::close);

      assertThat(isLive(backend, connection)).as("live").isFalse();
      assertThat(connection.getEnd().succeeded()).as("ended").isTrue();
      assertThat(driver.getCloseCount()).isEqualTo(1);
      assertThat(closeHandlerCount).hasValue(1);
    }

    @Test
    void closesNothingWhenTheBackendNeverOpened() throws TimeoutException {
      BackendReference backend = create(driver.specification(TestDriver.UNREACHABLE_URL, new Credentials(null, null)));
      catchThrowable(() -> connect(backend, IDLE_TIMEOUT));

      onContext(backend::close);

      assertThat(driver.getCloseCount()).isZero();
    }
  }

  @Nested
  class IdleTimeout {

    @Test
    void endsAConnectionWithoutCalls() throws TimeoutException {
      BackendReference backend = create();
      Connection connection = connect(backend, Duration.ofMillis(10));

      vertx.timer(500).await(TIMEOUT);

      assertThat(isLive(backend, connection)).as("live").isFalse();
      assertThat(connection.getEnd().succeeded()).as("ended").isTrue();
      assertThat(driver.getCloseCount()).isEqualTo(1);
      assertThat(closeHandlerCount).hasValue(1);
    }

    @Test
    void keepsAConnectionWithCalls() throws TimeoutException {
      BackendReference backend = create();
      Connection connection = connect(backend, Duration.ofMillis(2_000));

      for (int index = 0; index < 5; index++) {
        vertx.timer(500).await(TIMEOUT);
        restartIdleTimer(connection);
      }

      assertThat(isLive(backend, connection)).as("live").isTrue();
      assertThat(driver.getCloseCount()).isZero();
    }

    @Test
    void movesTheExpiryWithACall() throws TimeoutException {
      BackendReference backend = create();
      Connection connection = connect(backend, Duration.ofSeconds(10));
      Instant expireTime = expireTime(connection);

      vertx.timer(50).await(TIMEOUT);
      restartIdleTimer(connection);

      assertThat(expireTime(connection)).isAfter(expireTime);
    }
  }
}
