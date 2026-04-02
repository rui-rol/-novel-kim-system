CREATE DATABASE IF NOT EXISTS novel_kim DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE novel_kim;

CREATE TABLE IF NOT EXISTS sys_user (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  username VARCHAR(64) NOT NULL UNIQUE,
  password VARCHAR(255) NOT NULL,
  nickname VARCHAR(64),
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS novel_conceive (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL,
  theme VARCHAR(128),
  content TEXT,
  style VARCHAR(64),
  ending_type VARCHAR(64),
  ai_result_json JSON,
  update_version INT DEFAULT 1,
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  KEY idx_user_id (user_id)
);

CREATE TABLE IF NOT EXISTS novel_chapter (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  conceive_id BIGINT NOT NULL,
  chapter_title VARCHAR(128),
  chapter_content LONGTEXT,
  sort INT DEFAULT 0,
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  KEY idx_conceive_id (conceive_id)
);

CREATE TABLE IF NOT EXISTS novel_character_status (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  conceive_id BIGINT NOT NULL,
  character_name VARCHAR(64) NOT NULL,
  mood VARCHAR(64),
  favorability INT,
  situation VARCHAR(255),
  ability VARCHAR(255),
  secret_status VARCHAR(255),
  update_time DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  KEY idx_status_conceive (conceive_id)
);

CREATE TABLE IF NOT EXISTS ai_chat_record (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  conceive_id BIGINT NOT NULL,
  user_msg LONGTEXT,
  ai_reply LONGTEXT,
  chat_type VARCHAR(32) DEFAULT 'ADJUST',
  create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
  KEY idx_chat_conceive (conceive_id)
);
