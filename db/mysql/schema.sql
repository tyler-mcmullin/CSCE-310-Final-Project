USE bookstore;

CREATE TABLE users (
    id            INT AUTO_INCREMENT PRIMARY KEY,
    username      VARCHAR(50)  NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,          -- bcrypt hash
    email         VARCHAR(255) NOT NULL UNIQUE,
    role          ENUM('customer', 'manager') NOT NULL DEFAULT 'customer',
    created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- One row per active login. Logout deletes the row, which revokes the token.
CREATE TABLE sessions (
    jti        CHAR(36)  PRIMARY KEY,             -- JWT id
    user_id    INT       NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMP NOT NULL,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    INDEX idx_sessions_expires (expires_at)
);

CREATE TABLE orders (
    id         INT AUTO_INCREMENT PRIMARY KEY,
    user_id    INT           NOT NULL,
    total      DECIMAL(10,2) NOT NULL,
    status     ENUM('Pending', 'Paid') NOT NULL DEFAULT 'Pending',
    bill_path  VARCHAR(500)  NULL,                -- saved HTML bill
    created_at TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id),
    INDEX idx_orders_user (user_id),
    INDEX idx_orders_created (created_at)
);

-- Title and price are copied at purchase time so later book edits don't change old bills.
CREATE TABLE order_items (
    id       INT AUTO_INCREMENT PRIMARY KEY,
    order_id INT           NOT NULL,
    book_id  VARCHAR(24)   NOT NULL,              -- MongoDB ObjectId as a string
    title    VARCHAR(255)  NOT NULL,
    author   VARCHAR(255)  NOT NULL,
    price    DECIMAL(10,2) NOT NULL,
    quantity INT           NOT NULL DEFAULT 1,
    FOREIGN KEY (order_id) REFERENCES orders(id) ON DELETE CASCADE,
    INDEX idx_items_order (order_id),
    INDEX idx_items_book (book_id)
);
