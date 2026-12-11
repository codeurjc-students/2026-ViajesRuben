package com.ruben.backend.trip.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.ruben.backend.trip.dto.TripTelegramLinkDTO;
import com.ruben.backend.trip.dto.TripTelegramStatusDTO;
import com.ruben.backend.trip.service.TripTelegramService;
import java.time.Instant;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@Tag("A4")
@ExtendWith(MockitoExtension.class)
class TripTelegramControllerUnitTest {

  @Mock private TripTelegramService tripTelegramService;
  @InjectMocks private TripTelegramController controller;

  @Test
  void theStatusIsTheOneOfTheService() {
    TripTelegramStatusDTO status = new TripTelegramStatusDTO(true, true, false);
    when(tripTelegramService.getStatus(1L)).thenReturn(status);

    assertThat(controller.getStatus(1L)).isEqualTo(status);
  }

  @Test
  void theLinkIsTheOneOfTheService() {
    TripTelegramLinkDTO link =
        new TripTelegramLinkDTO(
            "https://t.me/tripmate_bot?startgroup=code&admin=invite_users",
            Instant.parse("2026-12-11T10:15:00Z"));
    when(tripTelegramService.createGroupLink(1L)).thenReturn(link);

    assertThat(controller.createGroupLink(1L)).isEqualTo(link);
  }
}
