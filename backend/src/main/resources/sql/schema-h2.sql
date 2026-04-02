DROP TABLE IF EXISTS ai_chat_record;
DROP TABLE IF EXISTS novel_character_status;
DROP TABLE IF EXISTS novel_chapter;
DROP TABLE IF EXISTS novel_conceive;
DROP TABLE IF EXISTS sys_user;

CREATE TABLE sys_user (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  username VARCHAR(64) NOT NULL UNIQUE,
  password VARCHAR(255) NOT NULL,
  nickname VARCHAR(64),
  create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE novel_conceive (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  theme VARCHAR(128),
  content TEXT,
  style VARCHAR(64),
  ending_type VARCHAR(64),
  ai_result_json CLOB,
  update_version INT DEFAULT 1,
  create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_conceive_user FOREIGN KEY (user_id) REFERENCES sys_user(id)
);

CREATE TABLE novel_chapter (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  conceive_id BIGINT NOT NULL,
  chapter_title VARCHAR(128),
  chapter_content CLOB,
  sort INT DEFAULT 0,
  create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_chapter_conceive FOREIGN KEY (conceive_id) REFERENCES novel_conceive(id)
);

CREATE TABLE novel_character_status (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  conceive_id BIGINT NOT NULL,
  character_name VARCHAR(64) NOT NULL,
  mood VARCHAR(64),
  favorability INT,
  situation VARCHAR(255),
  ability VARCHAR(255),
  secret_status VARCHAR(255),
  update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_status_conceive FOREIGN KEY (conceive_id) REFERENCES novel_conceive(id)
);

CREATE TABLE ai_chat_record (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  conceive_id BIGINT NOT NULL,
  user_msg CLOB,
  ai_reply CLOB,
  chat_type VARCHAR(32) DEFAULT 'ADJUST',
  create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_chat_conceive FOREIGN KEY (conceive_id) REFERENCES novel_conceive(id)
);

INSERT INTO sys_user (username, password, nickname) VALUES ('demo', '$2a$10$1D54gQVA0Vf3Mm6QhN9Pdude27QqwSxkiQjE8fM8u8h5xY2M6CCf.', '演示用户');
