package dev.cloudeko.state.tests;

import static org.assertj.core.api.Assertions.assertThat;

import dev.cloudeko.state.tests.HttpStateClient.JsonResponse;
import io.vertx.core.http.HttpMethod;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.Test;

class HttpJsonTest extends HttpServiceTest {

  @Test
  void connectsAndWritesWithTheBearerToken() throws TimeoutException {
    deploy();
    JsonObject connection = connect(new JsonObject().put("url", "test://db/orders").put("username", "anne")).body();
    String token = connection.getString("token");

    JsonResponse response = put("anne/7", token, new JsonObject().put("cart", 42));
    JsonObject entry = get("anne/7", token).body();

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
    JsonObject entry = get("anne", token).body();

    assertThat(entry.getString("key")).isEqualTo("anne");
    assertThat(entry.getString("value")).isEqualTo("cart");
  }

  @Test
  void deletesAnEntry() throws TimeoutException {
    deploy();
    String token = connect();
    put("anne/7", token, "cart");

    JsonObject deletion = http.send(HttpMethod.DELETE, "/v1/entries/anne/7", token, null).body();

    assertThat(deletion.getBoolean("deleted")).isTrue();
    assertThat(get("anne/7", token).statusCode()).isEqualTo(404);
  }

  @Test
  void listsTheEntriesOfAPrefix() throws TimeoutException {
    deploy();
    String token = connect();
    put("anne/7", token, "cart");
    put("bob/8", token, "cart");

    JsonObject page = http.send(HttpMethod.GET, "/v1/entries?prefix=anne/", token, null).body();

    assertThat(page.getJsonArray("entries")).hasSize(1);
    assertThat(page.getJsonArray("entries").getJsonObject(0).getString("key")).isEqualTo("anne/7");
  }

  @Test
  void failsAMissingEntryWith404() throws TimeoutException {
    deploy();
    String token = connect();

    JsonResponse response = get("anne/8", token);

    assertThat(response.statusCode()).isEqualTo(404);
    assertThat(response.grpcMessage()).isEqualTo("Key 'anne/8' has no entry.");
  }

  @Test
  void refusesABackendThatRefusesTheCredentialsWith403() throws TimeoutException {
    deploy();
    JsonObject sql = new JsonObject().put("url", "test://db/orders").put("username", "anne");

    JsonResponse response = connect(sql.put("password", TestDriver.WRONG_PASSWORD));

    assertThat(response.statusCode()).isEqualTo(403);
    String message = "Database 'test://db/orders' refused the credentials of user 'anne'.";
    assertThat(response.grpcMessage()).isEqualTo(message);
  }

  @Test
  void refusesABackendThatCannotBeReachedWith503() throws TimeoutException {
    deploy();

    JsonResponse response = connect(new JsonObject().put("url", TestDriver.UNREACHABLE_URL));

    assertThat(response.statusCode()).isEqualTo(503);
  }

  @Test
  void refusesADeleteWithAnEmptyEtagWith400() throws TimeoutException {
    deploy();
    String token = connect();
    put("anne/7", token, "cart");

    JsonResponse response = http.send(HttpMethod.DELETE, "/v1/entries/anne/7?condition.etag=", token, null);

    String message = "Field 'condition.etag' must not be empty.";
    assertThat(response.statusCode()).isEqualTo(400);
    assertThat(response.body()).isEqualTo(new JsonObject().put("code", 3).put("message", message).put("details",
        new JsonArray()));
    assertThat(get("anne/7", token).statusCode()).isEqualTo(200);
  }

  @Test
  void passesAnEmptyEtagInTheQueryOfAGet() throws TimeoutException {
    deploy();
    String token = connect();
    put("anne/7", token, "cart");

    JsonResponse response = http.send(HttpMethod.GET, "/v1/entries/anne/7?condition.etag=", token, null);

    assertThat(response.statusCode()).isEqualTo(200);
  }
}
