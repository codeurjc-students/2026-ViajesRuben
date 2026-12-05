package com.ruben.backend.ai.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * One request to the AI model: who made it, what for, which model, how it ended and when. It never
 * holds the prompt. The user is only an id, so that this package does not depend on the user
 * domain; the database still checks it with a foreign key.
 */
@Entity
@Table(name = "ai_request")
public class AiRequest {

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(nullable = false)
  private Long userId;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private AiRequestType type;

  @Column(nullable = false, length = 100)
  private String model;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private AiRequestResult result;

  @Column(nullable = false)
  private Instant createdAt;

  protected AiRequest() {}

  public AiRequest(Long userId, AiRequestType type, String model, AiRequestResult result) {
    this.userId = userId;
    this.type = type;
    this.model = model;
    this.result = result;
    // The database keeps microseconds: cut here, so what is returned matches what is read.
    this.createdAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
  }

  public Long getId() {
    return id;
  }

  public Long getUserId() {
    return userId;
  }

  public AiRequestType getType() {
    return type;
  }

  public String getModel() {
    return model;
  }

  public AiRequestResult getResult() {
    return result;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }
}
