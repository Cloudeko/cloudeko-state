package dev.cloudeko.state.tests.driver;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import dev.cloudeko.state.driver.ServerUrl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class ServerUrlTest {

  private static final String CREDENTIALS_IN_URL = "Field 'sql.url' must not hold a user or a password: set them in"
      + " 'username' and 'password'.";

  @ParameterizedTest(name = "{0}")
  @CsvSource(delimiter = '|', textBlock = """
      postgresql://db.example.com/orders         | postgresql://db.example.com:5432/orders
      POSTGRESQL://DB.Example.com:5432/orders    | postgresql://db.example.com:5432/orders
      postgresql://db.example.com:6543/orders    | postgresql://db.example.com:6543/orders
      postgresql://10.0.0.1/orders?sslmode=require | postgresql://10.0.0.1:5432/orders?sslmode=require
      postgresql://[::1]/orders                  | postgresql://[::1]:5432/orders
      """)
  void hasANormalForm(String url, String normalForm) {
    assertThat(new ServerUrl("sql.url", url, 5432)).hasToString(normalForm);
  }

  @ParameterizedTest(name = "{0}")
  @ValueSource(strings = { "postgresql://anne:made-up-secret@db/orders", "postgresql://anne@db/orders",
      "postgresql://db/orders?password=made-up-secret", "postgresql://db/orders?sslmode=require&User=anne" })
  void refusesAUserOrAPassword(String url) {
    Throwable failure = catchThrowable(() -> new ServerUrl("sql.url", url, 5432));

    assertThat(failure).isInstanceOf(IllegalArgumentException.class).hasMessage(CREDENTIALS_IN_URL);
  }

  @ParameterizedTest(name = "{0}")
  @ValueSource(strings = { "db.example.com", "postgresql:orders", "postgresql:///orders" })
  void refusesAUrlWithoutHost(String url) {
    Throwable failure = catchThrowable(() -> new ServerUrl("sql.url", url, 5432));

    assertThat(failure).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("'sql.url'");
  }

  @Test
  void refusesTextThatIsNotAUrlWithoutShowingIt() {
    Throwable failure = catchThrowable(() -> new ServerUrl("redis.url", "redis://anne:made up secret@db", 6379));

    assertThat(failure).isInstanceOf(IllegalArgumentException.class).hasMessage("Field 'redis.url' is not a URL.");
  }

  @Test
  void refusesAnEmptyUrlAsMissing() {
    Throwable failure = catchThrowable(() -> new ServerUrl("redis.url", "", 6379));

    assertThat(failure).isInstanceOf(IllegalArgumentException.class).hasMessage("Field 'redis.url' is missing.");
  }
}
