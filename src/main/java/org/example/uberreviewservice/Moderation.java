package org.example.uberreviewservice;

import com.example.contracts.App;
import com.example.contracts.PageOf;
import com.example.kafkasupport.AuditLog;
import com.example.websupport.Caller;
import com.example.websupport.TableQuery;
import com.example.websupport.TableRequest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;

/** Reports by the people who were rated, and what moderators decide about them. */
@Service
class Moderation {

    enum State {
        /** Waiting for a decision. */
        REPORTED,
        HIDDEN
    }

    record ReviewRow(Long id, Long bookingId, App author, Long riderId, Long driverId, String content, double rating, String reportReason, Instant reportedAt,
                     boolean hidden, Instant moderatedAt, Instant createdAt) {
    }

    private final JdbcClient db;
    private final ReviewRepository reviews;
    private final Ratings ratings;
    private final AuditLog audit;

    Moderation(JdbcClient db, ReviewRepository reviews, Ratings ratings, AuditLog audit) {
        this.db = db;
        this.reviews = reviews;
        this.ratings = ratings;
        this.audit = audit;
    }

    PageOf<ReviewRow> search(State state, String q, TableRequest table) {
        TableQuery<ReviewRow> query = TableQuery.of(ReviewRow.class, "select * from review", "id")
                .where("content like ? or booking_id = ?", TableQuery.contains(q), TableQuery.id(q))
                .sortable("reportedAt", "reported_at").sortable("rating", "rating").sortable("createdAt", "created_at");
        if (state != null) {
            query.where(state == State.HIDDEN ? "hidden = 1" : "reported_at is not null and moderated_at is null");
        }
        return query.page(db, table);
    }

    /** The latest 100 comments about the caller. */
    List<ReceivedReview> received(Caller caller) {
        boolean driver = caller.has("ROLE_DRIVER");
        return db.sql("select id, content, rating, reported_at is not null as reported from review where hidden = 0 and content is not null and author = ? and "
                        + (driver ? "driver_id" : "rider_id") + " = ? order by id desc limit 100")
                .params((driver ? App.RIDER : App.DRIVER).name(), caller.id()).query(TableQuery.rows(ReceivedReview.class)).list();
    }

    /** Reporting twice is harmless. What a moderator decided stays. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void report(Caller caller, Long id, String reason) {
        Review review = reviews.findById(id).filter(r -> isAbout(caller, r) && !r.isHidden()).orElseThrow(() -> notFound(id));
        if (review.getReportedAt() == null) {
            review.setReportedAt(Instant.now());
            review.setReportReason(reason);
        }
    }

    private static boolean isAbout(Caller caller, Review review) {
        return review.getAuthor() == App.RIDER ? caller.has("ROLE_DRIVER") && caller.is(review.getDriverId())
                : caller.has("ROLE_RIDER") && caller.is(review.getRiderId());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void decide(Caller caller, Long id, ModerationRequest request) {
        Review review = reviews.findById(id).orElseThrow(() -> notFound(id));
        audit.entry(caller.id(), request.hidden() ? "review.hide" : "review.keep", "review:" + id).change("hidden", review.isHidden(), request.hidden()).note(request.note()).save();
        review.setHidden(request.hidden());
        review.setModeratedAt(Instant.now());
        reviews.saveAndFlush(review);
        ratings.update(review);
    }

    private static ResponseStatusException notFound(Long id) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Review " + id + " not found");
    }
}
