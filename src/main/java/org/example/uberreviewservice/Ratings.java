package org.example.uberreviewservice;

import com.example.contracts.App;
import com.example.contracts.RatingChanged;
import com.example.kafkasupport.Outbox;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** Keeps the averages. They are calculated from the reviews, one change at a time per person, so they are always right. */
@Component
class Ratings {

    private final JdbcClient db;
    private final Outbox outbox;

    Ratings(JdbcClient db, Outbox outbox) {
        this.db = db;
        this.outbox = outbox;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void update(Review review) {
        boolean byRider = review.getAuthor() == App.RIDER;
        App role = byRider ? App.DRIVER : App.RIDER;
        Long userId = byRider ? review.getDriverId() : review.getRiderId();
        if (userId == null) {
            return; // an old review
        }
        // Also makes another change for this person wait until this one is saved
        db.sql("insert into rating (role, user_id, average, count) values (?, ?, 0, 0) on duplicate key update count = count").params(role.name(), userId).update();
        // A read of its own: inside the update it would lock the reviews that others are saving
        db.sql("select coalesce(avg(rating), 0) as average, count(*) as count from review where hidden = 0 and author = ? and " + (byRider ? "driver_id" : "rider_id") + " = ?")
                .params(review.getAuthor().name(), userId).query(row -> {
                    double average = row.getDouble("average");
                    long count = row.getLong("count");
                    db.sql("update rating set average = ?, count = ? where role = ? and user_id = ?").params(average, count, role.name(), userId).update();
                    outbox.add(RatingChanged.of(role, userId, average, count));
                });
    }
}
