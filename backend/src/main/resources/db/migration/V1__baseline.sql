-- Schema of release 0.2, as Hibernate generated it, dumped from a 0.2 database. Tables are ordered so that
-- every foreign key points at a table that already exists. Databases that come from 0.2 never execute this file.

CREATE TABLE `image` (
  `id` binary(16) NOT NULL,
  `content_type` varchar(255) NOT NULL,
  `created_at` datetime(6) NOT NULL,
  `data` mediumblob NOT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `users` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `email` varchar(255) NOT NULL,
  `name` varchar(255) DEFAULT NULL,
  `password` varchar(255) NOT NULL,
  `registration_date` date DEFAULT NULL,
  `role` enum('ADMIN','USER') NOT NULL,
  `status` enum('ACTIVE','BLOCKED') NOT NULL,
  `avatar_id` binary(16) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK6dotkott2kjsp8vw4d0m25fb7` (`email`),
  UNIQUE KEY `UKrsulcn2gynjy3cddpwmosv881` (`avatar_id`),
  CONSTRAINT `FK19lflpg5seis4dwrm2lvjlxfv` FOREIGN KEY (`avatar_id`) REFERENCES `image` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `trip` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `budget` decimal(10,2) DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `description` varchar(2000) DEFAULT NULL,
  `destination` varchar(100) NOT NULL,
  `end_date` date NOT NULL,
  `name` varchar(100) NOT NULL,
  `published` bit(1) NOT NULL DEFAULT b'0',
  `published_at` datetime(6) DEFAULT NULL,
  `start_date` date NOT NULL,
  `copied_from_id` bigint DEFAULT NULL,
  `cover_image_id` binary(16) DEFAULT NULL,
  `creator_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK30ynq1en0l2lqfq7wak15cq5l` (`cover_image_id`),
  KEY `FKjjca1lksaqlkv5noet2l4xw80` (`copied_from_id`),
  KEY `FKk0v7mj9y59ls6qimnstxglnym` (`creator_id`),
  CONSTRAINT `FKi3i9wrtf8msd4iqymgbchdlo9` FOREIGN KEY (`cover_image_id`) REFERENCES `image` (`id`),
  CONSTRAINT `FKjjca1lksaqlkv5noet2l4xw80` FOREIGN KEY (`copied_from_id`) REFERENCES `trip` (`id`),
  CONSTRAINT `FKk0v7mj9y59ls6qimnstxglnym` FOREIGN KEY (`creator_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `activity` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `category` enum('ACCOMMODATION','FOOD','LEISURE','OTHER','SIGHTSEEING','TRANSPORT') DEFAULT NULL,
  `cost` decimal(10,2) DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `date` date NOT NULL,
  `description` varchar(2000) DEFAULT NULL,
  `end_time` time DEFAULT NULL,
  `location` varchar(200) DEFAULT NULL,
  `name` varchar(100) NOT NULL,
  `start_time` time DEFAULT NULL,
  `author_id` bigint NOT NULL,
  `image_id` binary(16) DEFAULT NULL,
  `trip_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKqrqu9j1tgap38njinbphylwyt` (`image_id`),
  KEY `idx_activity_trip_date_start` (`trip_id`,`date`,`start_time`),
  KEY `FKenkqf7j2ybbur2vngd3u1l8ao` (`author_id`),
  CONSTRAINT `FK14q3exfg0yp2b8lb2fmbnxyde` FOREIGN KEY (`trip_id`) REFERENCES `trip` (`id`),
  CONSTRAINT `FKenkqf7j2ybbur2vngd3u1l8ao` FOREIGN KEY (`author_id`) REFERENCES `users` (`id`),
  CONSTRAINT `FKh8f3y0he0ha43htl3i636nr9n` FOREIGN KEY (`image_id`) REFERENCES `image` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `activity_log_entry` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `action` enum('CREATED','DELETED','UPDATED') NOT NULL,
  `activity_name` varchar(100) NOT NULL,
  `changed_fields` varchar(200) DEFAULT NULL,
  `created_at` datetime(6) NOT NULL,
  `user_name` varchar(255) NOT NULL,
  `activity_id` bigint DEFAULT NULL,
  `trip_id` bigint NOT NULL,
  `user_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_activity_log_trip_created` (`trip_id`,`created_at`),
  KEY `FKojydycaji2nsufi7euhie76ub` (`activity_id`),
  KEY `FK6u5mhm2o9efyfc2oa1x1c9j8a` (`user_id`),
  CONSTRAINT `FK5bhc610w7aqcch87ns226btt3` FOREIGN KEY (`trip_id`) REFERENCES `trip` (`id`),
  CONSTRAINT `FK6u5mhm2o9efyfc2oa1x1c9j8a` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`),
  CONSTRAINT `FKojydycaji2nsufi7euhie76ub` FOREIGN KEY (`activity_id`) REFERENCES `activity` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `invitation` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `invited_email` varchar(255) NOT NULL,
  `responded_at` datetime(6) DEFAULT NULL,
  `sent_at` datetime(6) NOT NULL,
  `status` enum('ACCEPTED','PENDING','REJECTED') NOT NULL,
  `token` varchar(64) NOT NULL,
  `invited_user_id` bigint DEFAULT NULL,
  `inviter_id` bigint NOT NULL,
  `trip_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UKfunieanksedscty7v083u19jm` (`token`),
  KEY `idx_invitation_trip_email_status` (`trip_id`,`invited_email`,`status`),
  KEY `FK8hd0i7xj9gy3hahlyk85qc58r` (`invited_user_id`),
  KEY `FK1sbs5kjclfgc042n9xaa9gj92` (`inviter_id`),
  CONSTRAINT `FK1sbs5kjclfgc042n9xaa9gj92` FOREIGN KEY (`inviter_id`) REFERENCES `users` (`id`),
  CONSTRAINT `FK8hd0i7xj9gy3hahlyk85qc58r` FOREIGN KEY (`invited_user_id`) REFERENCES `users` (`id`),
  CONSTRAINT `FKftagsfh2l078qrqrwci32scnf` FOREIGN KEY (`trip_id`) REFERENCES `trip` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `participation` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `joined_at` datetime(6) NOT NULL,
  `trip_id` bigint NOT NULL,
  `user_id` bigint NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_participation_trip_user` (`trip_id`,`user_id`),
  KEY `FKt6kjfjn4ns10i9qhuhwg7s8l` (`user_id`),
  CONSTRAINT `FKe0erubmiobxpxyx8ymr5t7e7s` FOREIGN KEY (`trip_id`) REFERENCES `trip` (`id`),
  CONSTRAINT `FKt6kjfjn4ns10i9qhuhwg7s8l` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
