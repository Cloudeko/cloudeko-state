package dev.cloudeko.state.sql.tests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import dev.cloudeko.state.api.v1.ConnectRequest;
import dev.cloudeko.state.sql.SqlDriver;
import dev.cloudeko.state.sql.impl.SqlSpecification;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class SqlDriverTest {

  private static final String CREDENTIALS_IN_URL = "Field 'sql.url' must not hold a user or a password: set them in"
      + " 'username' and 'password'.";

  private final SqlDriver driver = new SqlDriver();

  private SqlSpecification read(String url) {
    ConnectRequest.Builder request = ConnectRequest.newBuilder().setStore("orders");
    request.getSqlBuilder().setUrl(url).setUsername("anne").setPassword("made-up-secret");
    return (SqlSpecification) driver.readSpecification(request.build(), Path.of("/data"));
  }

  @ParameterizedTest(name = "{0}")
  @CsvSource(delimiter = '|', textBlock = """
      postgresql://db.example.com/orders           | postgresql://db.example.com:5432/orders
      POSTGRESQL://DB.Example.com:5432/orders      | postgresql://db.example.com:5432/orders
      postgresql://db.example.com:6543/orders      | postgresql://db.example.com:6543/orders
      postgresql://10.0.0.1/orders?sslmode=require | postgresql://10.0.0.1:5432/orders?sslmode=require
      postgresql://[::1]/orders                    | postgresql://[::1]:5432/orders
      mariadb://db.example.com/orders              | mariadb://db.example.com:3306/orders
      """)
  void hasANormalForm(String url, String normalForm) {
    assertThat(read(url).url()).isEqualTo(normalForm);
  }

  @ParameterizedTest(name = "{0}")
  @ValueSource(strings = { "postgresql://anne:made-up-secret@db/orders", "postgresql://anne@db/orders",
      "postgresql://db/orders?password=made-up-secret", "postgresql://db/orders?sslmode=require&User=anne" })
  void refusesAUserOrAPassword(String url) {
    Throwable failure = catchThrowable(() -> read(url));

    assertThat(failure).isInstanceOf(IllegalArgumentException.class).hasMessage(CREDENTIALS_IN_URL);
  }

  @ParameterizedTest(name = "{0}")
  @ValueSource(strings = { "postgresql:orders", "postgresql:///orders" })
  void refusesAUrlWithoutHost(String url) {
    Throwable failure = catchThrowable(() -> read(url));

    String message = "Field 'sql.url' must be a URL with a host, not '" + url + "'.";
    assertThat(failure).isInstanceOf(IllegalArgumentException.class).hasMessage(message);
  }

  @Test
  void refusesTextThatIsNotAUrlWithoutShowingIt() {
    Throwable failure = catchThrowable(() -> read("postgresql://anne:made up secret@db"));

    assertThat(failure).isInstanceOf(IllegalArgumentException.class).hasMessage("Field 'sql.url' is not a URL.");
  }
}
