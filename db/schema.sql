/*!40101 SET NAMES utf8mb4 */;
-- Lexiprint schema (3NF). Re-running it wipes all data, including profiles and favourites.
CREATE DATABASE IF NOT EXISTS lexiprint CHARACTER SET utf8mb4;
USE lexiprint;
DROP TABLE IF EXISTS confusion_stats, typo_log, favorites, profiles, word_relations,
  word_categories, categories, examples, meanings, words;
CREATE TABLE words (
  id INT AUTO_INCREMENT PRIMARY KEY,
  word VARCHAR(64) NOT NULL UNIQUE,
  phonetic VARCHAR(128),
  audio_url VARCHAR(255),
  audio_credit VARCHAR(255),
  soundex_code CHAR(4),
  metaphone_code VARCHAR(64),
  frequency_rank INT,
  INDEX idx_soundex (soundex_code),
  INDEX idx_metaphone (metaphone_code)
);
CREATE TABLE meanings (
  id INT AUTO_INCREMENT PRIMARY KEY,
  word_id INT NOT NULL,
  part_of_speech VARCHAR(32) NOT NULL,
  definition TEXT NOT NULL,
  INDEX idx_pos (part_of_speech),
  FOREIGN KEY (word_id) REFERENCES words(id) ON DELETE CASCADE
);
CREATE TABLE examples (
  id INT AUTO_INCREMENT PRIMARY KEY,
  meaning_id INT NOT NULL,
  sentence TEXT NOT NULL,
  FOREIGN KEY (meaning_id) REFERENCES meanings(id) ON DELETE CASCADE
);
-- Custom categories only. Part-of-speech categories are derived from meanings.
CREATE TABLE categories (
  id INT AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(40) NOT NULL UNIQUE
);
CREATE TABLE word_categories (
  word_id INT NOT NULL,
  category_id INT NOT NULL,
  PRIMARY KEY (word_id, category_id),
  INDEX idx_category (category_id),
  FOREIGN KEY (word_id) REFERENCES words(id) ON DELETE CASCADE,
  FOREIGN KEY (category_id) REFERENCES categories(id) ON DELETE CASCADE
);
-- related_word is text, not a foreign key: a synonym may not be in the dictionary.
CREATE TABLE word_relations (
  word_id INT NOT NULL,
  related_word VARCHAR(64) NOT NULL,
  relation ENUM('synonym','antonym') NOT NULL,
  PRIMARY KEY (word_id, related_word, relation),
  FOREIGN KEY (word_id) REFERENCES words(id) ON DELETE CASCADE
);
CREATE TABLE profiles (
  id INT AUTO_INCREMENT PRIMARY KEY,
  name VARCHAR(40) NOT NULL UNIQUE
);
CREATE TABLE favorites (
  profile_id INT NOT NULL,
  word_id INT NOT NULL,
  PRIMARY KEY (profile_id, word_id),
  FOREIGN KEY (profile_id) REFERENCES profiles(id) ON DELETE CASCADE,
  FOREIGN KEY (word_id) REFERENCES words(id) ON DELETE CASCADE
);
-- chosen is text so that history survives deleting a word.
CREATE TABLE typo_log (
  id INT AUTO_INCREMENT PRIMARY KEY,
  profile_id INT NOT NULL,
  typed VARCHAR(64) NOT NULL,
  chosen VARCHAR(64) NOT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  INDEX idx_profile_typed (profile_id, typed),
  FOREIGN KEY (profile_id) REFERENCES profiles(id) ON DELETE CASCADE
);
-- A summary of typo_log (could be recomputed from it), kept so ranking is fast.
CREATE TABLE confusion_stats (
  profile_id INT NOT NULL,
  kind ENUM('SUB','TRANSPOSE','MISSING','EXTRA','MISSING_DOUBLE','EXTRA_DOUBLE') NOT NULL,
  typed_part VARCHAR(2) NOT NULL,
  intended_part VARCHAR(2) NOT NULL,
  count INT NOT NULL,
  PRIMARY KEY (profile_id, kind, typed_part, intended_part),
  FOREIGN KEY (profile_id) REFERENCES profiles(id) ON DELETE CASCADE
);
