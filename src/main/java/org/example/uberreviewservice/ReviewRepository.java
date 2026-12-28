package org.example.uberreviewservice;

import com.example.contracts.App;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ReviewRepository extends JpaRepository<Review, Long> {

    List<Review> findByAuthorAndRiderId(App author, Long riderId);

    List<Review> findByAuthorAndDriverId(App author, Long driverId);
}
