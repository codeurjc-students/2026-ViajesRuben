-- One row per request to the AI model. Neither the API key nor the prompt is stored.
CREATE TABLE `ai_request` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL,
  `type` enum('GENERATE','REORGANIZE') NOT NULL,
  `model` varchar(100) NOT NULL,
  `result` enum('ERROR','SUCCESS') NOT NULL,
  `created_at` datetime(6) NOT NULL,
  PRIMARY KEY (`id`),
  CONSTRAINT `fk_ai_request_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
