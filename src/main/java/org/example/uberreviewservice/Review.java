package org.example.uberreviewservice;

import com.example.contracts.App;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

@Entity
@Getter
@Setter
public class Review {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long bookingId;
    /** The side that wrote it. The other side is the one who is rated. */
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private App author;
    private Long riderId;
    private Long driverId;
    private String content;
    private Double rating;
    private String reportReason;
    private Instant reportedAt;
    private boolean hidden;
    private Instant moderatedAt;
    @CreationTimestamp
    private Instant createdAt;
    @UpdateTimestamp
    private Instant updatedAt;
}
