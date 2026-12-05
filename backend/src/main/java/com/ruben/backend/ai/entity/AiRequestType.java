package com.ruben.backend.ai.entity;

/** What the AI model is asked for: a new itinerary (A1) or the reorganization of one (A2). */
public enum AiRequestType {
  GENERATE,
  REORGANIZE
}
