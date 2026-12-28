-- booking_id points to a record in the booking service, so there is no foreign key.
CREATE TABLE review
(
    id         BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    booking_id BIGINT       NOT NULL,
    content    VARCHAR(255) NOT NULL,
    rating     DOUBLE       NOT NULL,
    created_at DATETIME(6)  NOT NULL,
    updated_at DATETIME(6)  NOT NULL,
    CONSTRAINT uc_review_booking UNIQUE (booking_id)
);
