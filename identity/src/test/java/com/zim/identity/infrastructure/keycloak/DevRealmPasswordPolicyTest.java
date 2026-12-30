package com.zim.identity.infrastructure.keycloak;

import com.zim.identity.domain.valueobject.PlainPassword;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The realm must never refuse a password the registration contract accepts:
 * the only rule it may have is a length of at most the shortest one.
 */
class DevRealmPasswordPolicyTest {

  @Test
  void shouldNotBeStricterThanTheRegistrationContract() throws IOException {
    String realm = Files.readString(
        Path.of("../docker/keycloak/quine-realm.dev.json"));
    Matcher policy = Pattern
        .compile("\"passwordPolicy\"\\s*:\\s*\"([^\"]*)\"")
        .matcher(realm);

    assertThat(policy.find()).isTrue();
    Matcher length = Pattern.compile("length\\((\\d+)\\)")
        .matcher(policy.group(1));
    assertThat(length.matches()).as("only a length rule").isTrue();
    String shortest = "a".repeat(Integer.parseInt(length.group(1)));
    new PlainPassword(shortest + "a".repeat(
        Math.max(0, 12 - shortest.length())));
    assertThat(shortest.length()).isLessThanOrEqualTo(12);
  }
}
