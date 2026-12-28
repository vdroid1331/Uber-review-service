-- Both sides can rate a ride, once each. All reviews so far were written by riders.
ALTER TABLE review
    MODIFY content VARCHAR(255) NULL,
    ADD author    VARCHAR(32) NOT NULL DEFAULT 'RIDER',
    ADD driver_id BIGINT      NULL,
    ADD CONSTRAINT uc_review_booking_author UNIQUE (booking_id, author),
    DROP INDEX uc_review_booking,
    ADD INDEX idx_review_driver (driver_id);

-- The average of what a rider or driver received
CREATE TABLE rating
(
    role    VARCHAR(32) NOT NULL,
    user_id BIGINT      NOT NULL,
    average DOUBLE      NOT NULL,
    count   BIGINT      NOT NULL,
    PRIMARY KEY (role, user_id)
);

-- Events are saved with the change they describe and sent to Kafka afterwards.
CREATE TABLE outbox
(
    id         BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    topic      VARCHAR(128) NOT NULL,
    event_key  VARCHAR(128) NOT NULL,
    payload    TEXT         NOT NULL,
    created_at DATETIME(6)  NOT NULL,
    sent_at    DATETIME(6)  NULL,
    INDEX idx_outbox_sent (sent_at, id)
);
