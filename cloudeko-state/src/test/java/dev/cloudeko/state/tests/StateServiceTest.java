package dev.cloudeko.state.tests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

import dev.cloudeko.state.StateService;
import dev.cloudeko.state.StateServiceOptions;
import io.vertx.core.Future;
import io.vertx.core.file.FileSystemException;
import io.vertx.core.http.HttpClient;
import io.vertx.core.http.HttpClientRequest;
import io.vertx.core.http.HttpClientResponse;
import io.vertx.core.http.HttpMethod;
import io.vertx.core.http.RequestOptions;
import io.vertx.core.json.JsonObject;
import io.vertx.core.net.SocketAddress;
import io.vertx.ext.auth.authentication.TokenCredentials;
import java.io.IOException;
import java.net.SocketException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class StateServiceTest extends VertxTest {

  private static final String NO_TOKEN = "The call has no 'Authorization: Bearer' token: connect first.";

  @TempDir
  Path folder;

  private StateServiceOptions options;
  private HttpClient http;

  @BeforeEach
  void createOptions() {
    String dataDirectory = folder.resolve("data/state").toString();
    options = new StateServiceOptions().setDataDirectory(dataDirectory).setSocket(folder.resolve("state.sock").toString());
    http = vertx.createHttpClient();
  }

  @AfterEach
  void closeHttpClient() throws TimeoutException {
    http.close().await(TIMEOUT);
  }

  private String deploy() throws TimeoutException {
    return vertx.deployVerticle(StateService.create(options, List.of(new TestDriver()))).await(TIMEOUT);
  }

  private Throwable deployFailure() {
    return catchThrowable(this::deploy);
  }

  private HttpClientResponse send(HttpMethod method, String uri, String token, JsonObject body)
      throws TimeoutException {
    String authorization = token == null ? null : new TokenCredentials(token).toHttpAuthorization();
    return sendAuthorization(method, uri, authorization, body);
  }

  private HttpClientResponse sendAuthorization(HttpMethod method, String uri, String authorization, JsonObject body)
      throws TimeoutException {
    RequestOptions request = new RequestOptions().setServer(SocketAddress.domainSocketAddress(options.getSocket()));
    request.setMethod(method).setURI(uri).putHeader("content-type", "application/json");
    if (authorization != null) {
      request.putHeader("authorization", authorization);
    }
    HttpClientRequest httpRequest = http.request(request).await(TIMEOUT);
    Future<HttpClientResponse> response = body == null ? httpRequest.send() : httpRequest.send(body.toBuffer());
    return response.compose(received -> received.body().map(received)).await(TIMEOUT);
  }

  private JsonObject bodyOf(HttpClientResponse response) throws TimeoutException {
    return response.body().await(TIMEOUT).toJsonObject();
  }

  private JsonObject connectBody(JsonObject sql) {
    return new JsonObject().put("store", "orders").put("sql", sql);
  }

  private HttpClientResponse connect(JsonObject sql) throws TimeoutException {
    return send(HttpMethod.POST, "/v1/connections", null, connectBody(sql));
  }

  private String connect() throws TimeoutException {
    HttpClientResponse response = connect(new JsonObject().put("url", "test://db/orders"));
    return bodyOf(response).getString("token");
  }

  private HttpClientResponse put(String key, String token, Object value) throws TimeoutException {
    return send(HttpMethod.PUT, "/v1/entries/" + key, token, new JsonObject().put("value", value));
  }

  private HttpClientResponse get(String key, String token) throws TimeoutException {
    return send(HttpMethod.GET, "/v1/entries/" + key, token, null);
  }

  private String grpcMessage(HttpClientResponse response) {
    return URLDecoder.decode(response.getHeader("grpc-message"), StandardCharsets.UTF_8);
  }

  @Nested
  class Deploy {

    @Test
    void createsTheDataFolder() throws TimeoutException {
      deploy();

      assertThat(Path.of(options.getDataDirectory())).isDirectory().isEmptyDirectory();
    }

    @Test
    void replacesAFileAtThePathOfTheSocket() throws TimeoutException, IOException {
      Files.writeString(Path.of(options.getSocket()), "left over");

      deploy();

      HttpClientResponse response = send(HttpMethod.POST, "/v1/connections:disconnect", null, new JsonObject());
      assertThat(response.statusCode()).isEqualTo(401);
    }

    @Test
    void failsWhenTheFolderOfTheSocketIsMissing() {
      options.setSocket(folder.resolve("missing/state.sock").toString());

      Throwable failure = deployFailure();

      assertThat(failure).isInstanceOf(SocketException.class).hasMessageContaining("'" + options.getSocket() + "'");
    }

    @Test
    void failsWhenTheDataFolderIsAFile() throws IOException {
      Files.writeString(folder.resolve("file"), "not a folder");
      options.setDataDirectory(folder.resolve("file").toString());

      Throwable failure = deployFailure();

      assertThat(failure).isInstanceOf(FileSystemException.class).hasMessageContaining("Data folder");
    }

    @Test
    void refusesOptionsWithoutASocket() {
      StateServiceOptions withoutSocket = new StateServiceOptions().setDataDirectory(folder.toString());

      Throwable failure = catchThrowable(() -> StateService.create(withoutSocket, List.of()));

      assertThat(failure).isInstanceOf(IllegalArgumentException.class).hasMessage("Field 'socket' is missing.");
    }

    @Test
    void refusesTwoDriversWithOneName() {
      Throwable failure = catchThrowable(() -> StateService.create(options, List.of(new TestDriver(), new TestDriver())));

      assertThat(failure).isInstanceOf(IllegalArgumentException.class).hasMessage("Driver 'sql' is given twice.");
    }

    @Test
    void refusesAConnectionToADriverThatTheServiceLacks() throws TimeoutException {
      deploy();
      JsonObject body = new JsonObject().put("store", "orders").put("memory", new JsonObject());

      HttpClientResponse response = send(HttpMethod.POST, "/v1/connections", null, body);

      assertThat(response.statusCode()).isEqualTo(400);
      assertThat(grpcMessage(response)).isEqualTo("The service has no driver 'memory'.");
    }
  }

  @Nested
  class Undeploy {

    @Test
    void closesTheSocket() throws TimeoutException {
      String deploymentId = deploy();
      SocketAddress socket = SocketAddress.domainSocketAddress(options.getSocket());

      vertx.undeploy(deploymentId).await(TIMEOUT);

      RequestOptions request = new RequestOptions().setServer(socket).setURI("/v1/entries");
      assertThatThrownBy(() -> http.request(request).await(TIMEOUT));
    }
  }

  @Nested
  class HttpJson {

    @Test
    void connectsAndWritesWithTheBearerToken() throws TimeoutException {
      deploy();
      JsonObject connection = bodyOf(connect(new JsonObject().put("url", "test://db/orders").put("username", "anne")));
      String token = connection.getString("token");

      HttpClientResponse response = put("anne/7", token, new JsonObject().put("cart", 42));
      JsonObject entry = bodyOf(get("anne/7", token));

      assertThat(connection.getString("store")).isEqualTo("orders");
      assertThat(response.statusCode()).isEqualTo(200);
      assertThat(entry.getString("key")).isEqualTo("anne/7");
      assertThat(entry.getJsonObject("value").getInteger("cart")).isEqualTo(42);
    }

    @Test
    void writesAKeyOfOneSegment() throws TimeoutException {
      deploy();
      String token = connect();

      put("anne", token, "cart");
      JsonObject entry = bodyOf(get("anne", token));

      assertThat(entry.getString("key")).isEqualTo("anne");
      assertThat(entry.getString("value")).isEqualTo("cart");
    }

    @Test
    void deletesAnEntry() throws TimeoutException {
      deploy();
      String token = connect();
      put("anne/7", token, "cart");

      JsonObject deletion = bodyOf(send(HttpMethod.DELETE, "/v1/entries/anne/7", token, null));

      assertThat(deletion.getBoolean("deleted")).isTrue();
      assertThat(get("anne/7", token).statusCode()).isEqualTo(404);
    }

    @Test
    void listsTheEntriesOfAPrefix() throws TimeoutException {
      deploy();
      String token = connect();
      put("anne/7", token, "cart");
      put("bob/8", token, "cart");

      JsonObject page = bodyOf(send(HttpMethod.GET, "/v1/entries?prefix=anne/", token, null));

      assertThat(page.getJsonArray("entries")).hasSize(1);
      assertThat(page.getJsonArray("entries").getJsonObject(0).getString("key")).isEqualTo("anne/7");
    }

    @Test
    void answersAMissingEntryWith404() throws TimeoutException {
      deploy();
      String token = connect();

      HttpClientResponse response = get("anne/8", token);

      assertThat(response.statusCode()).isEqualTo(404);
      assertThat(grpcMessage(response)).isEqualTo("Key 'anne/8' has no entry.");
    }

    @Test
    void refusesABackendThatRefusesTheCredentialsWith403() throws TimeoutException {
      deploy();
      JsonObject sql = new JsonObject().put("url", "test://db/orders").put("username", "anne");

      HttpClientResponse response = connect(sql.put("password", TestDriver.WRONG_PASSWORD));

      assertThat(response.statusCode()).isEqualTo(403);
      String message = "Database 'test://db/orders' refused the credentials of user 'anne'.";
      assertThat(grpcMessage(response)).isEqualTo(message);
    }

    @Test
    void refusesABackendThatCannotBeReachedWith503() throws TimeoutException {
      deploy();

      HttpClientResponse response = connect(new JsonObject().put("url", TestDriver.UNREACHABLE_URL));

      assertThat(response.statusCode()).isEqualTo(503);
    }
  }

  @Nested
  class Token {

    @Test
    void connectsWithoutAToken() throws TimeoutException {
      deploy();

      HttpClientResponse response = connect(new JsonObject().put("url", "test://db/orders"));

      assertThat(response.statusCode()).isEqualTo(200);
      assertThat(bodyOf(response).getString("token")).matches("[A-Za-z0-9_-]{43}");
    }

    @Test
    void answersTheStatusWithAToken() throws TimeoutException {
      deploy();
      String token = connect();

      JsonObject status = bodyOf(send(HttpMethod.GET, "/v1/status", token, null));

      assertThat(status.getInteger("connectionCount")).isEqualTo(1);
      assertThat(status.getInteger("backendCount")).isEqualTo(1);
      assertThat(status.getString("version")).isNotEmpty();
    }

    @Test
    void refusesTheStatusWithoutATokenWith401() throws TimeoutException {
      deploy();

      HttpClientResponse response = send(HttpMethod.GET, "/v1/status", null, null);

      assertThat(response.statusCode()).isEqualTo(401);
      assertThat(bodyOf(response).getString("message")).isEqualTo(NO_TOKEN);
    }

    @Test
    void refusesACallWithoutTokenWith401AndAJsonBody() throws TimeoutException {
      deploy();

      HttpClientResponse response = get("anne/7", null);

      assertThat(response.statusCode()).isEqualTo(401);
      assertThat(bodyOf(response)).isEqualTo(new JsonObject().put("code", 16).put("message", NO_TOKEN));
      assertThat(grpcMessage(response)).isEqualTo(NO_TOKEN);
    }

    @ParameterizedTest
    @ValueSource(strings = { "Basic YW5uZTpzZWNyZXQ=", "Bearer", "Bearer ", "token" })
    void refusesAHeaderThatIsNotABearerToken(String authorization) throws TimeoutException {
      deploy();

      HttpClientResponse response = sendAuthorization(HttpMethod.GET, "/v1/entries/anne/7", authorization, null);

      assertThat(response.statusCode()).isEqualTo(401);
      assertThat(bodyOf(response).getString("message")).contains("Authorization");
    }

    @Test
    void acceptsTheSchemeInLowerCase() throws TimeoutException {
      deploy();
      String token = connect();

      HttpClientResponse response = sendAuthorization(HttpMethod.GET, "/v1/entries/anne/7", "bearer " + token, null);

      assertThat(response.statusCode()).isEqualTo(404);
    }

    @Test
    void refusesATokenThatWasNeverGiven() throws TimeoutException {
      deploy();

      HttpClientResponse response = get("anne/7", "A".repeat(43));

      assertThat(response.statusCode()).isEqualTo(401);
      String message = bodyOf(response).getString("message");
      assertThat(message).isEqualTo("The token is not a live connection: connect again.");
    }

    @Test
    void refusesATokenAfterDisconnect() throws TimeoutException {
      deploy();
      String token = connect();

      HttpClientResponse disconnect = send(HttpMethod.POST, "/v1/connections:disconnect", token, new JsonObject());

      assertThat(disconnect.statusCode()).isEqualTo(200);
      assertThat(get("anne/7", token).statusCode()).isEqualTo(401);
    }

    @Test
    void refusesATokenAfterTheIdleTimeout() throws TimeoutException {
      deploy();
      JsonObject body = connectBody(new JsonObject().put("url", "test://db/orders")).put("idleTimeout", "10s");
      String token = bodyOf(send(HttpMethod.POST, "/v1/connections", null, body)).getString("token");

      vertx.timer(10_500).await(TIMEOUT);

      assertThat(get("anne/7", token).statusCode()).isEqualTo(401);
    }
  }
}
