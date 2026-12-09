package com.ruben.backend.telegram.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/** One update of `getUpdates`, with only the fields that the features A3 to A6 read. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record Update(
    @JsonProperty("update_id") long updateId,
    Message message,
    @JsonProperty("my_chat_member") ChatMemberUpdated myChatMember) {}
