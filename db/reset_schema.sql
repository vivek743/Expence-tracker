-- DESTRUCTIVE DEVELOPMENT RESET: deletes ALL users, categories, subcategories, and expenses.
-- Stop the application before running. Re-register an account afterward.
-- Complete development schema. Run only for initial setup or an intentional reset.
CREATE DATABASE IF NOT EXISTS expense_tracker
    CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE expense_tracker;

-- Drop children before parents so foreign-key checks can remain enabled.
DROP TABLE IF EXISTS expense;
DROP TABLE IF EXISTS subcategory;
DROP TABLE IF EXISTS category;
DROP TABLE IF EXISTS app_user;

CREATE TABLE app_user (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(100) NOT NULL,
    email VARCHAR(254) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_app_user_email UNIQUE (email)
) ENGINE=InnoDB;

CREATE TABLE category (
    category_id INT NOT NULL AUTO_INCREMENT,
    category_name VARCHAR(50) NOT NULL,
    owner_id BIGINT NOT NULL,
    PRIMARY KEY (category_id),
    CONSTRAINT uk_category_owner_name UNIQUE (owner_id, category_name),
    CONSTRAINT fk_category_owner FOREIGN KEY (owner_id) REFERENCES app_user(id)
) ENGINE=InnoDB;

CREATE TABLE subcategory (
    subcategory_id INT NOT NULL AUTO_INCREMENT,
    subcategory_name VARCHAR(255) NOT NULL,
    category_id INT NOT NULL,
    PRIMARY KEY (subcategory_id),
    CONSTRAINT uk_subcategory_category_name UNIQUE (category_id, subcategory_name),
    CONSTRAINT fk_subcategory_category FOREIGN KEY (category_id) REFERENCES category(category_id)
) ENGINE=InnoDB;

CREATE TABLE expense (
    id INT NOT NULL AUTO_INCREMENT,
    amount DECIMAL(12,2) NOT NULL,
    expense_date DATE NOT NULL,
    description VARCHAR(255) NULL,
    payment_type ENUM('ACCOUNT', 'CASH', 'CARD') NOT NULL,
    category_id INT NOT NULL,
    subcategory_id INT NULL,
    owner_id BIGINT NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_expense_category FOREIGN KEY (category_id) REFERENCES category(category_id),
    CONSTRAINT fk_expense_subcategory FOREIGN KEY (subcategory_id) REFERENCES subcategory(subcategory_id),
    CONSTRAINT fk_expense_owner FOREIGN KEY (owner_id) REFERENCES app_user(id),
    INDEX idx_expense_owner_date_id (owner_id, expense_date, id)
) ENGINE=InnoDB;
