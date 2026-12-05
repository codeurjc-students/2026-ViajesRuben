package com.ruben.backend.ai.repository;

import com.ruben.backend.ai.entity.AiRequest;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AiRequestRepository extends JpaRepository<AiRequest, Long> {}
