-- A4: the Telegram group of a trip, its invite link and the one-time code that links the group.
ALTER TABLE `trip`
  ADD COLUMN `telegram_group_id` bigint DEFAULT NULL,
  ADD COLUMN `telegram_invite_link` varchar(255) DEFAULT NULL,
  ADD COLUMN `telegram_group_code` varchar(64) DEFAULT NULL,
  ADD COLUMN `telegram_group_code_expires_at` datetime(6) DEFAULT NULL,
  ADD CONSTRAINT `uk_trip_telegram_group_id` UNIQUE (`telegram_group_id`),
  ADD CONSTRAINT `uk_trip_telegram_group_code` UNIQUE (`telegram_group_code`);
