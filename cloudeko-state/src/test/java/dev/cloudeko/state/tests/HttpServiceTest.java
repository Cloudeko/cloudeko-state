package dev.cloudeko.state.tests;

import dev.cloudeko.state.StateService;
import dev.cloudeko.state.StateServiceOptions;
import dev.cloudeko.state.tests.HttpStateClient.JsonResponse;
import io.vertx.core.http.HttpMethod;
import io.vertx.core.json.JsonObject;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;

abstract class HttpServiceTest extends VertxTest {

  @TempDir
  Path folder;

  StateServiceOptions options;
  HttpStateClient http;

  @BeforeEach
  void createOptions() {
    String dataDirectory = folder.resolve("data/state").toString();
    String socket = folder.resolve("state.sock").toString();
    options = new StateServiceOptions().setDataDirectory(dataDirectory).setSocket(socket);
    http = new HttpStateClient(vertx, options.getSocket());
  }

  @AfterEach
  void closeHttpClient() throws TimeoutException {
    http.close().await(TIMEOUT);
  }

  String deploy() throws TimeoutException {
    return vertx.deployVerticle(StateService.create(options, List.of(new TestDriver()))).await(TIMEOUT);
  }

  JsonResponse connect(JsonObject sql) throws TimeoutException {
    return http.send(HttpMethod.POST, "/v1/connections", null, new JsonObject().put("store", "orders").put("sql", sql));
  }

  String connect() throws TimeoutException {
    return connect(new JsonObject().put("url", "test://db/orders")).body().getString("token");
  }

  JsonResponse put(String key, String token, Object value) throws TimeoutException {
    return http.send(HttpMethod.PUT, "/v1/entries/" + key, token, new JsonObject().put("value", value));
  }

  JsonResponse get(String key, String token) throws TimeoutException {
    return http.send(HttpMethod.GET, "/v1/entries/" + key, token, null);
  }
}
