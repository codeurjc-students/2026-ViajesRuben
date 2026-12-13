package com.ruben.backend.notification.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.ruben.backend.notification.config.MailProperties;
import com.ruben.backend.trip.dto.GroupInvite;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("A5")
class GroupInviteComposerUnitTest {

  private static final String LINK = "https://t.me/+abc";

  private static GroupInviteComposer composer(String publicUrl) {
    return new GroupInviteComposer(new MailProperties("from@example.com", publicUrl));
  }

  @Test
  void theMessageHasTheTripNameTheGroupLinkAndTheTripLink() {
    String text = composer("https://tripmate.example").compose(7L, new GroupInvite("Rome", LINK));

    assertThat(text)
        .contains("«Rome»", LINK, "https://tripmate.example/trips/7")
        .doesNotContain("{");
  }

  @Test
  void aTrailingSlashOfThePublicUrlIsNotRepeated() {
    String text = composer("https://tripmate.example/ ").compose(7L, new GroupInvite("Rome", LINK));

    assertThat(text).contains("https://tripmate.example/trips/7");
  }

  @Test
  void theNameIsShownAsItWasTyped() {
    String name = "*Rome* _2027_ [a](b) {inviteLink} $1";

    String text = composer("https://tripmate.example").compose(7L, new GroupInvite(name, LINK));

    assertThat(text).contains("«" + name + "»");
  }

  @Test
  void lineBreaksInTheNameAreNotKept() {
    String text =
        composer("https://tripmate.example").compose(7L, new GroupInvite("Rome\r\nfake", LINK));

    assertThat(text).contains("«Rome fake»");
  }

  @Test
  void theInviteIsPrintedWithoutItsLink() {
    assertThat(new GroupInvite("Rome", LINK).toString()).contains("Rome").doesNotContain(LINK);
  }
}
