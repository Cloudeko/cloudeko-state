package dev.cloudeko.state.tests;

import static org.assertj.core.api.Assertions.assertThat;

import dev.cloudeko.state.tests.HttpStateClient.JsonResponse;
import io.vertx.core.http.HttpMethod;
import io.vertx.core.json.JsonObject;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class TokenTest extends HttpServiceTest {

  private static final String NO_TOKEN = "The call has no 'Authorization: Bearer' token: connect first.";

  @Test
  void connectsWithoutAToken() throws TimeoutException {
    deploy();

    JsonResponse response = connect(new JsonObject().put("url", "test://db/orders"));

    assertThat(response.statusCode()).isEqualTo(200);
    assertThat(response.body().getString("token")).matches("[A-Za-z0-9_-]{43}");
  }

  @Test
  void returnsTheStatusWithAToken() throws TimeoutException {
    deploy();
    String token = connect();

    JsonObject status = http.send(HttpMethod.GET, "/v1/status", token, null).body();

    assertThat(status.getInteger("connectionCount")).isEqualTo(1);
    assertThat(status.getInteger("backendCount")).isEqualTo(1);
    assertThat(status.getString("version")).isNotEmpty();
  }

  @Test
  void refusesTheStatusWithoutATokenWith401() throws TimeoutException {
    deploy();

    JsonResponse response = http.send(HttpMethod.GET, "/v1/status", null, null);

    assertThat(response.statusCode()).isEqualTo(401);
    assertThat(response.body().getString("message")).isEqualTo(NO_TOKEN);
  }

  @Test
  void refusesACallWithoutTokenWith401AndAJsonBody() throws TimeoutException {
    deploy();

    JsonResponse response = get("anne/7", null);

    assertThat(response.statusCode()).isEqualTo(401);
    assertThat(response.body()).isEqualTo(new JsonObject().put("code", 16).put("message", NO_TOKEN));
    assertThat(response.grpcMessage()).isEqualTo(NO_TOKEN);
  }

  @ParameterizedTest
  @ValueSource(strings = { "Basic YW5uZTpzZWNyZXQ=", "Bearer", "Bearer ", "token" })
  void refusesAHeaderThatIsNotABearerToken(String authorization) throws TimeoutException {
    deploy();

    JsonResponse response = http.sendAuthorization(HttpMethod.GET, "/v1/entries/anne/7", authorization, null);

    assertThat(response.statusCode()).isEqualTo(401);
    assertThat(response.body().getString("message")).contains("Authorization");
  }

  @Test
  void acceptsTheSchemeInLowerCase() throws TimeoutException {
    deploy();
    String token = connect();

    JsonResponse response = http.sendAuthorization(HttpMethod.GET, "/v1/entries/anne/7", "bearer " + token, null);

    assertThat(response.statusCode()).isEqualTo(404);
  }

  @Test
  void refusesATokenThatWasNeverGiven() throws TimeoutException {
    deploy();

    JsonResponse response = get("anne/7", "A".repeat(43));

    assertThat(response.statusCode()).isEqualTo(401);
    assertThat(response.body().getString("message")).isEqualTo("The token is not a live connection: connect again.");
  }

  @Test
  void refusesATokenAfterDisconnect() throws TimeoutException {
    deploy();
    String token = connect();

    JsonResponse disconnect = http.send(HttpMethod.POST, "/v1/connections:disconnect", token, new JsonObject());

    assertThat(disconnect.statusCode()).isEqualTo(200);
    assertThat(disconnect.body()).isEqualTo(new JsonObject());
    assertThat(get("anne/7", token).statusCode()).isEqualTo(401);
  }

  @Test
  void refusesATokenAfterTheIdleTimeout() throws TimeoutException {
    deploy();
    JsonObject sql = new JsonObject().put("url", "test://db/orders");
    JsonObject body = new JsonObject().put("store", "orders").put("sql", sql).put("idleTimeout", "10s");
    String token = http.send(HttpMethod.POST, "/v1/connections", null, body).body().getString("token");

    vertx.timer(10_500).await(TIMEOUT);

    assertThat(get("anne/7", token).statusCode()).isEqualTo(401);
  }
}
