-- The rated person can report a comment. A moderator then keeps or hides it. Hidden reviews do not count in the average.
ALTER TABLE review
    ADD report_reason VARCHAR(255) NULL,
    ADD reported_at   DATETIME(6)  NULL,
    ADD hidden        BIT(1)       NOT NULL DEFAULT 0,
    ADD moderated_at  DATETIME(6)  NULL,
    ADD INDEX idx_review_reported (reported_at);
