package dev.cloudeko.state.tests.contract;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.protobuf.InvalidProtocolBufferException;
import com.google.protobuf.util.JsonFormat;
import dev.cloudeko.state.api.v1.ConnectRequest;
import dev.cloudeko.state.tests.HttpStateClient;
import dev.cloudeko.state.tests.HttpStateClient.JsonResponse;
import io.vertx.core.http.HttpMethod;
import io.vertx.core.json.JsonArray;
import io.vertx.core.json.JsonObject;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public abstract class HttpContractTest extends ContractTest {

  private static final String EMPTY_ETAG = "Field 'condition.etag' must not be empty.";

  private HttpStateClient http;
  private String token;

  @BeforeEach
  void connectOverHttp() throws TimeoutException, InvalidProtocolBufferException {
    http = new HttpStateClient(vertx, options.getSocket());
    ConnectRequest.Builder connectRequest = testBackend().connectRequest(testBackend().password());
    String request = JsonFormat.printer().print(connectRequest.setStore(newStoreName()));
    token = http.send(HttpMethod.POST, "/v1/connections", null, new JsonObject(request)).body().getString("token");
  }

  @AfterEach
  void closeHttpClient() throws TimeoutException {
    http.close().await(TIMEOUT);
  }

  private String put(String key, Object value) throws TimeoutException {
    JsonObject body = new JsonObject().put("value", value);
    return http.send(HttpMethod.PUT, "/v1/entries/" + key, token, body).body().getString("etag");
  }

  private JsonResponse delete(String uri) throws TimeoutException {
    return http.send(HttpMethod.DELETE, uri, token, null);
  }

  private int getStatusCode(String key) throws TimeoutException {
    return http.send(HttpMethod.GET, "/v1/entries/" + key, token, null).statusCode();
  }

  @Test
  void writesAndReadsAnEntry() throws TimeoutException {
    put("anne/7", new JsonObject().put("cart", 42));

    JsonResponse response = http.send(HttpMethod.GET, "/v1/entries/anne/7", token, null);

    assertThat(response.statusCode()).isEqualTo(200);
    assertThat(response.body().getString("key")).isEqualTo("anne/7");
    assertThat(response.body().getJsonObject("value")).isEqualTo(new JsonObject().put("cart", 42));
  }

  @Test
  void deletesWithTheEtagOfTheEntry() throws TimeoutException {
    String etag = put("anne/7", "cart");

    JsonResponse response = delete("/v1/entries/anne/7?condition.etag=" + etag);

    assertThat(response.statusCode()).isEqualTo(200);
    assertThat(response.body().getBoolean("deleted")).isTrue();
    assertThat(getStatusCode("anne/7")).isEqualTo(404);
  }

  @Test
  void refusesADeleteWithAnotherEtagWith409() throws TimeoutException {
    put("anne/7", "cart");

    JsonResponse response = delete("/v1/entries/anne/7?condition.etag=other");

    assertThat(response.statusCode()).isEqualTo(409);
    assertThat(response.grpcMessage()).isEqualTo("The condition on key 'anne/7' does not hold.");
    assertThat(getStatusCode("anne/7")).isEqualTo(200);
  }

  @Test
  void refusesADeleteWithAnEmptyEtagWith400() throws TimeoutException {
    put("anne/7", "cart");

    JsonResponse response = delete("/v1/entries/anne/7?condition.etag=");

    assertThat(response.statusCode()).isEqualTo(400);
    assertThat(response.body()).isEqualTo(new JsonObject().put("code", 3).put("message", EMPTY_ETAG).put("details",
        new JsonArray()));
    assertThat(response.grpcMessage()).isEqualTo(EMPTY_ETAG);
    assertThat(getStatusCode("anne/7")).isEqualTo(200);
  }

  @Test
  void refusesADeleteWithAnEmptyEtagBesideAnother() throws TimeoutException {
    String etag = put("anne/7", "cart");

    JsonResponse response = delete("/v1/entries/anne/7?condition.etag=" + etag + "&condition.etag=");

    assertThat(response.statusCode()).isEqualTo(400);
    assertThat(response.grpcMessage()).isEqualTo(EMPTY_ETAG);
    assertThat(getStatusCode("anne/7")).isEqualTo(200);
  }

  @Test
  void refusesADeleteWithAnEmptyEtagOfAMissingKey() throws TimeoutException {
    JsonResponse response = delete("/v1/entries/anne/8?condition.etag=");

    assertThat(response.statusCode()).isEqualTo(400);
    assertThat(response.grpcMessage()).isEqualTo(EMPTY_ETAG);
  }

  @Test
  void refusesAnEmptyEtagWithoutATokenWith401() throws TimeoutException {
    put("anne/7", "cart");

    JsonResponse response = http.send(HttpMethod.DELETE, "/v1/entries/anne/7?condition.etag=", null, null);

    assertThat(response.statusCode()).isEqualTo(401);
    assertThat(getStatusCode("anne/7")).isEqualTo(200);
  }

  @Test
  void refusesAWriteWithAnEmptyEtagWith400() throws TimeoutException {
    put("anne/7", "cart");
    JsonObject body = new JsonObject().put("value", "other").put("condition", new JsonObject().put("etag", ""));

    JsonResponse response = http.send(HttpMethod.PUT, "/v1/entries/anne/7", token, body);

    assertThat(response.statusCode()).isEqualTo(400);
    assertThat(response.body()).isEqualTo(new JsonObject().put("code", 3).put("message", EMPTY_ETAG).put("details",
        new JsonArray()));
    assertThat(response.grpcMessage()).isEqualTo(EMPTY_ETAG);
  }

  @Test
  void deletesWithoutAConditionWhenTheQueryHasNone() throws TimeoutException {
    put("anne/7", "cart");

    JsonResponse response = delete("/v1/entries/anne/7");

    assertThat(response.statusCode()).isEqualTo(200);
    assertThat(response.body().getBoolean("deleted")).isTrue();
  }
}
