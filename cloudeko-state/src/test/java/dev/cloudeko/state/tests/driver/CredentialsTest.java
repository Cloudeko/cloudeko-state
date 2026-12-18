package dev.cloudeko.state.tests.driver;

import static org.assertj.core.api.Assertions.assertThat;

import dev.cloudeko.state.driver.Credentials;
import org.junit.jupiter.api.Test;

class CredentialsTest {

  @Test
  void neverShowsThePassword() {
    assertThat(new Credentials("anne", "made-up-secret").toString()).contains("anne").doesNotContain("made-up-secret");
  }

  @Test
  void readsEmptyTextsAsMissing() {
    Credentials credentials = new Credentials("", "");

    assertThat(credentials.username()).isNull();
    assertThat(credentials.password()).isNull();
    assertThat(credentials.isEmpty()).isTrue();
  }

  @Test
  void isNotEmptyWithAPasswordAlone() {
    assertThat(new Credentials(null, "made-up-secret").isEmpty()).isFalse();
  }

  @Test
  void isNotEmptyWithAUsernameAlone() {
    assertThat(new Credentials("anne", null).isEmpty()).isFalse();
  }

  @Test
  void equalsCredentialsWithTheSameUsernameAndPassword() {
    assertThat(new Credentials("anne", "made-up-secret")).isEqualTo(new Credentials("anne", "made-up-secret"))
        .hasSameHashCodeAs(new Credentials("anne", "made-up-secret"));
  }

  @Test
  void differsByThePassword() {
    assertThat(new Credentials("anne", "made-up-secret")).isNotEqualTo(new Credentials("anne", "other-secret"));
  }

  @Test
  void equalsAMissingPasswordAndAnEmptyOne() {
    assertThat(new Credentials("anne", null)).isEqualTo(new Credentials("anne", ""));
  }
}
