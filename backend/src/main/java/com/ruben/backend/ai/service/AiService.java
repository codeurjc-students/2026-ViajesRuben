package com.ruben.backend.ai.service;

import com.ruben.backend.ai.client.AiClient;
import com.ruben.backend.ai.entity.AiRequest;
import com.ruben.backend.ai.entity.AiRequestResult;
import com.ruben.backend.ai.entity.AiRequestType;
import com.ruben.backend.ai.repository.AiRequestRepository;
import com.ruben.backend.common.error.AiQuotaExceededException;
import com.ruben.backend.common.error.AiUnavailableException;
import org.springframework.stereotype.Service;

/**
 * The single entry point to the AI model: the rest of the application calls this service, never an
 * {@link AiClient}. Every request is recorded, whether it succeeds or fails.
 */
@Service
public class AiService {

  private final AiClient aiClient;
  private final AiRequestRepository requestRepository;

  public AiService(AiClient aiClient, AiRequestRepository requestRepository) {
    this.aiClient = aiClient;
    this.requestRepository = requestRepository;
  }

  /**
   * Asks the model and records the request. It is deliberately not transactional, and must be
   * called outside a transaction: a slow answer would otherwise hold it open, and its rollback
   * would erase the record of a failed request.
   *
   * @param userId the user who makes the request
   * @return the text of the answer
   * @throws AiQuotaExceededException if the usage limit of the provider is reached
   * @throws AiUnavailableException on any other failure of the provider
   */
  public String generate(
      long userId,
      AiRequestType type,
      String systemInstruction,
      String userPrompt,
      boolean jsonResponse) {
    String answer;
    try {
      answer = aiClient.generate(type, systemInstruction, userPrompt, jsonResponse);
    } catch (RuntimeException e) {
      saveRequest(userId, type, AiRequestResult.ERROR);
      throw e;
    }
    saveRequest(userId, type, AiRequestResult.SUCCESS);
    return answer;
  }

  /** How many requests were ever made, failed ones included, for the platform metrics (I6). */
  public long countRequests() {
    return requestRepository.count();
  }

  private void saveRequest(long userId, AiRequestType type, AiRequestResult result) {
    requestRepository.save(new AiRequest(userId, type, aiClient.model(), result));
  }
}
