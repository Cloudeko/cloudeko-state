package dev.cloudeko.state.tests;

import dev.cloudeko.state.api.v1.ConnectRequest;
import dev.cloudeko.state.driver.Backend;
import dev.cloudeko.state.driver.BackendSpecification;
import dev.cloudeko.state.driver.Credentials;
import dev.cloudeko.state.driver.Driver;
import io.vertx.core.Future;
import io.vertx.core.Vertx;
import io.vertx.grpc.common.GrpcStatus;
import io.vertx.grpc.server.StatusException;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

public final class TestDriver implements Driver {

  public static final String UNREACHABLE_URL = "test://unreachable";
  public static final String WRONG_PASSWORD = "wrong-password";

  private final AtomicInteger connectCount = new AtomicInteger();
  private final AtomicInteger closeCount = new AtomicInteger();
  private final Map<String, TestStore> stores = new ConcurrentHashMap<>();

  @Override
  public String getName() {
    return "sql";
  }

  @Override
  public BackendSpecification readSpecification(ConnectRequest request, Path dataDirectory) {
    String url = request.getSql().getUrl();
    if (url.isEmpty()) {
      throw new IllegalArgumentException("Field 'sql.url' is missing.");
    }
    String scheme = url.substring(0, Math.max(url.indexOf(':'), 0));
    if (!scheme.equalsIgnoreCase("test")) {
      throw new IllegalArgumentException("Field 'sql.url' has scheme '" + scheme + "', not 'test'.");
    }
    Credentials credentials = new Credentials(request.getSql().getUsername(), request.getSql().getPassword());
    return specification(url.toLowerCase(Locale.ROOT), credentials);
  }

  public BackendSpecification specification(String url, Credentials credentials) {
    return new TestSpecification(this, url, credentials);
  }

  public int getConnectCount() {
    return connectCount.get();
  }

  public int getCloseCount() {
    return closeCount.get();
  }

  private record TestSpecification(TestDriver driver, String url, Credentials credentials) implements
      BackendSpecification {

    @Override
    public Future<Backend> connect(Vertx vertx) {
      if (url.equals(UNREACHABLE_URL)) {
        String message = "Database '" + url + "' cannot be used.";
        return Future.failedFuture(new StatusException(GrpcStatus.UNAVAILABLE, message));
      }
      if (WRONG_PASSWORD.equals(credentials.password())) {
        String message = "Database '" + url + "' refused the credentials of user '" + credentials.username() + "'.";
        return Future.failedFuture(new StatusException(GrpcStatus.PERMISSION_DENIED, message));
      }
      driver.connectCount.incrementAndGet();
      return Future.succeededFuture(new Backend() {

        @Override
        public TestStore getStore(String name) {
          return driver.stores.computeIfAbsent(name, _ -> new TestStore());
        }

        @Override
        public Future<Void> close() {
          driver.closeCount.incrementAndGet();
          return Future.succeededFuture();
        }
      });
    }
  }
}
