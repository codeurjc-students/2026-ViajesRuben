package com.ruben.backend.telegram.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** A chat: `type` is private, group, supergroup or channel; `title` only exists for groups. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record Chat(long id, String type, String title) {}
