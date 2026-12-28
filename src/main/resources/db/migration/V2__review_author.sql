-- Older reviews have no author, so only staff can see or remove them.
ALTER TABLE review ADD rider_id BIGINT NULL, ADD INDEX idx_review_rider (rider_id);
