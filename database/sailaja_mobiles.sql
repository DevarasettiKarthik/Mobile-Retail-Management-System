CREATE DATABASE  IF NOT EXISTS `sailaja_mobiles` /*!40100 DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci */ /*!80016 DEFAULT ENCRYPTION='N' */;
USE `sailaja_mobiles`;
-- MySQL dump 10.13  Distrib 8.0.46, for Win64 (x86_64)
--
-- Host: localhost    Database: sailaja_mobiles
-- ------------------------------------------------------
-- Server version	8.0.46

/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!50503 SET NAMES utf8 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;

--
-- Table structure for table `giveaway_draws`
--

DROP TABLE IF EXISTS `giveaway_draws`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `giveaway_draws` (
  `giveaway_id` int NOT NULL,
  `entry_id` bigint NOT NULL,
  `eligible_count` bigint NOT NULL,
  `drawn_at` timestamp(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`giveaway_id`),
  KEY `fk_draw_entry` (`giveaway_id`,`entry_id`),
  CONSTRAINT `fk_draw_entry` FOREIGN KEY (`giveaway_id`, `entry_id`) REFERENCES `giveaway_entries` (`giveaway_id`, `entry_id`) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `giveaway_entries`
--

DROP TABLE IF EXISTS `giveaway_entries`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `giveaway_entries` (
  `entry_id` bigint NOT NULL AUTO_INCREMENT,
  `giveaway_id` int NOT NULL,
  `entry_code` char(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  `full_name` varchar(100) NOT NULL,
  `email` varchar(254) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  `created_at` timestamp(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `email_verified_at` timestamp(6) NULL DEFAULT NULL,
  `verification_token_hash` binary(32) DEFAULT NULL,
  `verification_expires_at` timestamp(6) NULL DEFAULT NULL,
  `verification_generation` int NOT NULL DEFAULT '0',
  `verification_requests` int NOT NULL DEFAULT '0',
  `verification_requested_at` timestamp(6) NULL DEFAULT NULL,
  `verification_next_attempt_at` timestamp(6) NULL DEFAULT NULL,
  `verification_attempts` int NOT NULL DEFAULT '0',
  `verification_lease` char(36) CHARACTER SET ascii COLLATE ascii_bin DEFAULT NULL,
  `instagram_user_id` varchar(64) CHARACTER SET ascii COLLATE ascii_bin DEFAULT NULL,
  PRIMARY KEY (`entry_id`),
  UNIQUE KEY `uq_giveaway_email` (`giveaway_id`,`email`),
  UNIQUE KEY `uq_giveaway_entry_code` (`entry_code`),
  UNIQUE KEY `uq_giveaway_entry_pair` (`giveaway_id`,`entry_id`),
  UNIQUE KEY `uq_giveaway_verification_token` (`verification_token_hash`),
  UNIQUE KEY `uq_giveaway_instagram` (`giveaway_id`,`instagram_user_id`),
  KEY `idx_giveaway_verified_entries` (`giveaway_id`,`email_verified_at`,`entry_id`),
  KEY `idx_verification_mail_due` (`verification_next_attempt_at`,`entry_id`),
  CONSTRAINT `fk_entry_giveaway` FOREIGN KEY (`giveaway_id`) REFERENCES `giveaways` (`giveaway_id`) ON DELETE RESTRICT,
  CONSTRAINT `fk_entry_ig_invite` FOREIGN KEY (`giveaway_id`, `instagram_user_id`) REFERENCES `giveaway_instagram_invites` (`giveaway_id`, `instagram_user_id`) ON DELETE RESTRICT
) ENGINE=InnoDB AUTO_INCREMENT=35 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `giveaway_ig_rate_gate`
--

DROP TABLE IF EXISTS `giveaway_ig_rate_gate`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `giveaway_ig_rate_gate` (
  `owner_ig_id` varchar(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  `next_allowed_at` timestamp(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`owner_ig_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `giveaway_instagram_campaigns`
--

DROP TABLE IF EXISTS `giveaway_instagram_campaigns`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `giveaway_instagram_campaigns` (
  `giveaway_id` int NOT NULL,
  `owner_ig_id` varchar(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  `media_id` varchar(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  `mode` varchar(8) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  PRIMARY KEY (`giveaway_id`),
  UNIQUE KEY `uq_ig_reel` (`owner_ig_id`,`media_id`),
  CONSTRAINT `fk_ig_campaign` FOREIGN KEY (`giveaway_id`) REFERENCES `giveaways` (`giveaway_id`) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `giveaway_instagram_invites`
--

DROP TABLE IF EXISTS `giveaway_instagram_invites`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `giveaway_instagram_invites` (
  `giveaway_id` int NOT NULL,
  `instagram_user_id` varchar(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  `invite_nonce` char(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  `token_hash` binary(32) NOT NULL,
  `instagram_username` varchar(64) CHARACTER SET ascii COLLATE ascii_bin DEFAULT NULL,
  `comment_id` varchar(64) CHARACTER SET ascii COLLATE ascii_bin DEFAULT NULL,
  `dm_status` varchar(16) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  `created_at` timestamp(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  `claimed_at` timestamp(6) NULL DEFAULT NULL,
  PRIMARY KEY (`giveaway_id`,`instagram_user_id`),
  UNIQUE KEY `uq_ig_token` (`token_hash`),
  UNIQUE KEY `uq_ig_comment` (`comment_id`),
  KEY `idx_ig_dm_queue` (`dm_status`,`created_at`),
  CONSTRAINT `fk_ig_invite` FOREIGN KEY (`giveaway_id`) REFERENCES `giveaway_instagram_campaigns` (`giveaway_id`) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `giveaways`
--

DROP TABLE IF EXISTS `giveaways`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `giveaways` (
  `giveaway_id` int NOT NULL AUTO_INCREMENT,
  `title` varchar(150) NOT NULL,
  `prize` varchar(200) NOT NULL,
  `description` text,
  `participation_instructions` text,
  `image_url` varchar(255) DEFAULT NULL,
  `start_date` date NOT NULL,
  `end_date` date NOT NULL,
  `status` enum('DRAFT','PUBLISHED','COMPLETED') NOT NULL DEFAULT 'DRAFT',
  `winner_announcement` varchar(500) DEFAULT NULL,
  `created_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` timestamp NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`giveaway_id`),
  CONSTRAINT `chk_giveaway_dates` CHECK ((`end_date` >= `start_date`))
) ENGINE=InnoDB AUTO_INCREMENT=5 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `products`
--

DROP TABLE IF EXISTS `products`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `products` (
  `product_id` int NOT NULL AUTO_INCREMENT,
  `product_code` varchar(30) NOT NULL,
  `product_name` varchar(100) NOT NULL,
  `brand` varchar(50) NOT NULL,
  `category` varchar(20) NOT NULL,
  `specifications` varchar(255) NOT NULL,
  `price` decimal(10,2) NOT NULL,
  `stock_quantity` int unsigned NOT NULL DEFAULT '0',
  `image_url` varchar(255) NOT NULL,
  `is_active` tinyint(1) NOT NULL DEFAULT '1',
  `is_demo` tinyint(1) NOT NULL DEFAULT '1',
  PRIMARY KEY (`product_id`),
  UNIQUE KEY `product_code` (`product_code`),
  CONSTRAINT `chk_product_categories` CHECK ((`category` in (_utf8mb4'MOBILE',_utf8mb4'KEYPAD',_utf8mb4'TELEVISION',_utf8mb4'CHARGER',_utf8mb4'CABLE',_utf8mb4'EARPHONE',_utf8mb4'EARBUDS',_utf8mb4'NECKBAND',_utf8mb4'SCREEN_PROTECTOR',_utf8mb4'POUCH',_utf8mb4'POWER_BANK',_utf8mb4'MEMORY_CARD',_utf8mb4'SMARTWATCH',_utf8mb4'SPEAKER',_utf8mb4'SOUNDBAR',_utf8mb4'ACCESSORY'))),
  CONSTRAINT `products_chk_1` CHECK ((`price` >= 0))
) ENGINE=InnoDB AUTO_INCREMENT=208 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Table structure for table `store_service_requests`
--

DROP TABLE IF EXISTS `store_service_requests`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `store_service_requests` (
  `request_id` bigint NOT NULL AUTO_INCREMENT,
  `reference` char(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
  `request_type` varchar(12) NOT NULL,
  `customer_name` varchar(100) NOT NULL,
  `phone` varchar(10) NOT NULL,
  `product_id` int DEFAULT NULL,
  `product_name` varchar(100) DEFAULT NULL,
  `device_model` varchar(120) DEFAULT NULL,
  `device_condition` varchar(20) DEFAULT NULL,
  `details` varchar(500) DEFAULT NULL,
  `visit_date` date DEFAULT NULL,
  `status` varchar(12) NOT NULL DEFAULT 'NEW',
  `admin_note` varchar(300) DEFAULT NULL,
  `created_at` timestamp(6) NULL DEFAULT CURRENT_TIMESTAMP(6),
  `updated_at` timestamp(6) NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (`request_id`),
  UNIQUE KEY `reference` (`reference`),
  KEY `product_id` (`product_id`),
  KEY `idx_store_service_status` (`request_type`,`status`,`request_id`),
  KEY `idx_store_service_phone` (`phone`,`created_at`),
  CONSTRAINT `store_service_requests_ibfk_1` FOREIGN KEY (`product_id`) REFERENCES `products` (`product_id`) ON DELETE RESTRICT,
  CONSTRAINT `store_service_requests_chk_1` CHECK ((`request_type` in (_utf8mb4'PICKUP',_utf8mb4'EXCHANGE',_utf8mb4'REPAIR'))),
  CONSTRAINT `store_service_requests_chk_2` CHECK ((`status` in (_utf8mb4'NEW',_utf8mb4'CONTACTED',_utf8mb4'CONFIRMED',_utf8mb4'COMPLETED',_utf8mb4'CANCELLED'))),
  CONSTRAINT `store_service_requests_chk_3` CHECK ((((`request_type` = _utf8mb4'PICKUP') and (`product_id` is not null)) or ((`request_type` <> _utf8mb4'PICKUP') and (`product_id` is null))))
) ENGINE=InnoDB AUTO_INCREMENT=6 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping events for database 'sailaja_mobiles'
--

--
-- Dumping routines for database 'sailaja_mobiles'
--
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

-- Dump completed on 2026-12-26  0:50:31
