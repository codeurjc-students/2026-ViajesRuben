package com.ruben.backend.user.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ruben.backend.user.dto.TelegramLinkDTO;
import com.ruben.backend.user.dto.TelegramStatusDTO;
import com.ruben.backend.user.service.TelegramLinkService;
import java.time.Instant;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

@Tag("A3")
@ExtendWith(MockitoExtension.class)
class UserTelegramControllerUnitTest {

  @Mock private TelegramLinkService telegramLinkService;
  @InjectMocks private UserTelegramController controller;

  @Test
  void theStatusIsTheOneOfTheService() {
    TelegramStatusDTO status = new TelegramStatusDTO(true, false);
    when(telegramLinkService.getStatus(7L)).thenReturn(status);

    assertThat(controller.getStatus(7L)).isEqualTo(status);
  }

  @Test
  void theLinkIsTheOneOfTheService() {
    TelegramLinkDTO link =
        new TelegramLinkDTO(
            "https://t.me/tripmate_bot?start=code", Instant.parse("2026-12-10T10:15:00Z"));
    when(telegramLinkService.createLink(7L)).thenReturn(link);

    assertThat(controller.createLink(7L)).isEqualTo(link);
  }

  @Test
  void disconnectingAnswersNoContent() {
    ResponseEntity<Void> response = controller.disconnect(7L);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
    verify(telegramLinkService).disconnect(7L);
  }
}
