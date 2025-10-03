package org.example.uberreviewservice.models;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.persistence.*;
import lombok.*;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.util.Date;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Inheritance(strategy=InheritanceType.JOINED)
@Table(name = "booking_review")
//@JsonIgnoreProperties({"hibernateLazyInitializer", "handler", "booking"})
public class Review extends BaseModel {

    @Column(nullable = false)
    private String content;

    private Double rating;


    @OneToOne(cascade = {CascadeType.ALL}, fetch = FetchType.LAZY)
    @JoinColumn(nullable = false)
    private Booking booking;

    @Override
    public String toString() {
        return "Review: " + this.content +  " " + this.rating + " " + "Booking: " + this.booking.getId() + this.createdAt;
    }


}
