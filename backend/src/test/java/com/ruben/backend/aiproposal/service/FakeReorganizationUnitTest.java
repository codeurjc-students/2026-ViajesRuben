package com.ruben.backend.aiproposal.service;

import static com.ruben.backend.aiproposal.service.ReorganizationTestData.END;
import static com.ruben.backend.aiproposal.service.ReorganizationTestData.START;
import static com.ruben.backend.aiproposal.service.ReorganizationTestData.activity;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.ruben.backend.activity.dto.ActivityDTO;
import com.ruben.backend.activity.dto.OutsideDatesDTO;
import com.ruben.backend.activity.dto.TripConflictsDTO;
import com.ruben.backend.ai.client.FakeAiClient;
import com.ruben.backend.ai.entity.AiRequestType;
import com.ruben.backend.aiproposal.dto.ScheduleChangeDTO;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/** The fake provider reads the real prompt, and its answer passes the real parser. */
@Tag("A2")
class FakeReorganizationUnitTest {

  private final JsonMapper jsonMapper = JsonMapper.builder().build();

  @Test
  void theFakeAnswerToTheRealPromptIsAValidChange() {
    ActivityDTO late = activity(3, "Late \"show\"", END.plusDays(2), "20:00", "21:30");
    String prompt =
        new ReorganizationPromptBuilder(jsonMapper)
            .userPrompt(
                START,
                END,
                List.of(late),
                new TripConflictsDTO(
                    List.of(), List.of(new OutsideDatesDTO(3L, late.name(), late.date())), null));

    String answer =
        new FakeAiClient(jsonMapper).generate(AiRequestType.REORGANIZE, "", prompt, true);

    assertThat(
            new ReorganizationParser(jsonMapper)
                .parse(answer, START, END, Map.of(3L, late))
                .orElseThrow())
        .extracting(
            ScheduleChangeDTO::date, ScheduleChangeDTO::startTime, ScheduleChangeDTO::endTime)
        .containsExactly(tuple(END, LocalTime.of(8, 0), LocalTime.of(9, 30)));
  }
}
