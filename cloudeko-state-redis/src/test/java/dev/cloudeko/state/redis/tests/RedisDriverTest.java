package dev.cloudeko.state.redis.tests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import dev.cloudeko.state.api.v1.ConnectRequest;
import dev.cloudeko.state.redis.RedisDriver;
import dev.cloudeko.state.redis.impl.RedisSpecification;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class RedisDriverTest {

  private static final String CREDENTIALS_IN_URL = "Field 'redis.url' must not hold a user or a password: set them in"
      + " 'username' and 'password'.";

  private final RedisDriver driver = new RedisDriver();

  private RedisSpecification read(String url) {
    ConnectRequest.Builder request = ConnectRequest.newBuilder().setStore("orders");
    request.getRedisBuilder().setUrl(url).setPassword("made-up-secret");
    return (RedisSpecification) driver.readSpecification(request.build(), Path.of("/data"));
  }

  @ParameterizedTest(name = "{0}")
  @CsvSource(delimiter = '|', textBlock = """
      redis://cache.example.com/0          | redis://cache.example.com:6379/0
      REDIS://Cache.Example.com:6380       | redis://cache.example.com:6380
      rediss://cache.example.com           | rediss://cache.example.com:6379
      redis://[::1]                        | redis://[::1]:6379
      """)
  void hasANormalForm(String url, String normalForm) {
    assertThat(read(url).url()).isEqualTo(normalForm);
  }

  @ParameterizedTest(name = "{0}")
  @ValueSource(strings = { "redis://anne:made-up-secret@cache", "redis://:made-up-secret@cache",
      "redis://cache?password=made-up-secret", "redis://cache?USER=anne" })
  void refusesAUserOrAPassword(String url) {
    Throwable failure = catchThrowable(() -> read(url));

    assertThat(failure).isInstanceOf(IllegalArgumentException.class).hasMessage(CREDENTIALS_IN_URL);
  }

  @ParameterizedTest(name = "{0}")
  @ValueSource(strings = { "cache.example.com", "redis:cache", "redis:///0" })
  void refusesAUrlWithoutHost(String url) {
    Throwable failure = catchThrowable(() -> read(url));

    String message = "Field 'redis.url' must be a URL with a host, not '" + url + "'.";
    assertThat(failure).isInstanceOf(IllegalArgumentException.class).hasMessage(message);
  }

  @Test
  void refusesTextThatIsNotAUrlWithoutShowingIt() {
    Throwable failure = catchThrowable(() -> read("redis://anne:made up secret@cache"));

    assertThat(failure).isInstanceOf(IllegalArgumentException.class).hasMessage("Field 'redis.url' is not a URL.");
  }

  @Test
  void refusesAnEmptyUrlAsMissing() {
    Throwable failure = catchThrowable(() -> read(""));

    assertThat(failure).isInstanceOf(IllegalArgumentException.class).hasMessage("Field 'redis.url' is missing.");
  }

  @Test
  void refusesAUrlOfAnotherScheme() {
    Throwable failure = catchThrowable(() -> read("http://cache.example.com"));

    String message = "Field 'redis.url' must be a 'redis://' or 'rediss://' URL, not 'http://cache.example.com:6379'.";
    assertThat(failure).isInstanceOf(IllegalArgumentException.class).hasMessage(message);
  }
}
