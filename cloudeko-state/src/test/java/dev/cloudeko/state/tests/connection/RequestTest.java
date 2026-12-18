package dev.cloudeko.state.tests.connection;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import dev.cloudeko.state.connection.Etag;
import dev.cloudeko.state.connection.KeyPrefix;
import dev.cloudeko.state.connection.PageSize;
import dev.cloudeko.state.connection.PageToken;
import io.vertx.grpc.common.GrpcStatus;
import io.vertx.grpc.server.StatusException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class RequestTest {

  private void assertInvalid(Throwable failure, String text) {
    assertThat(failure).isInstanceOf(StatusException.class);
    StatusException status = (StatusException) failure;
    assertThat(status.status()).isEqualTo(GrpcStatus.INVALID_ARGUMENT);
    assertThat(status.message()).contains(text);
  }

  @Nested
  class Page {

    @Test
    void readsTheTokenItEncoded() {
      String token = new PageToken("anne/7").encode();

      assertThat(new PageToken(token, new KeyPrefix("anne/")).lastKey()).isEqualTo("anne/7");
    }

    @Test
    void startsAtTheFirstPageWithoutToken() {
      assertThat(new PageToken("", new KeyPrefix("anne/")).lastKey()).isNull();
    }

    @Test
    void refusesATokenOfAnotherPrefix() {
      String token = new PageToken("bob/7").encode();

      Throwable failure = catchThrowable(() -> new PageToken(token, new KeyPrefix("anne/")));

      assertInvalid(failure, "'page_token'");
    }

    @Test
    void refusesATokenThatIsNotBase64() {
      Throwable failure = catchThrowable(() -> new PageToken("not base64!", new KeyPrefix("")));

      assertInvalid(failure, "'page_token'");
    }

    @Test
    void refusesATokenThatIsNotAKey() {
      byte[] key = "anne//7".getBytes(StandardCharsets.UTF_8);
      String token = Base64.getUrlEncoder().withoutPadding().encodeToString(key);

      Throwable failure = catchThrowable(() -> new PageToken(token, new KeyPrefix("")));

      assertInvalid(failure, "'page_token'");
    }

    @Test
    void asksFor100EntriesForASizeOf0() {
      assertThat(new PageSize(0).size()).isEqualTo(100);
    }

    @Test
    void keepsASizeOf1000() {
      assertThat(new PageSize(1000).size()).isEqualTo(1000);
    }
  }

  @Nested
  class Condition {

    @Test
    void keepsAnEtag() {
      assertThat(new Etag("7").etag()).isEqualTo("7");
    }

    @Test
    void refusesAnEmptyEtag() {
      Throwable failure = catchThrowable(() -> new Etag(""));

      assertInvalid(failure, "Field 'condition.etag' must not be empty.");
    }
  }
}
