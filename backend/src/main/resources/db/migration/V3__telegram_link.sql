-- A3: the Telegram account of a user and the one-time code that links it.
ALTER TABLE `users`
  ADD COLUMN `telegram_user_id` bigint DEFAULT NULL,
  ADD COLUMN `telegram_link_token` varchar(64) DEFAULT NULL,
  ADD COLUMN `telegram_link_expires_at` datetime(6) DEFAULT NULL,
  ADD CONSTRAINT `uk_users_telegram_user_id` UNIQUE (`telegram_user_id`),
  ADD CONSTRAINT `uk_users_telegram_link_token` UNIQUE (`telegram_link_token`);
