package com.app.meridian.prefect;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PrefectPostRepository extends JpaRepository<PrefectPost, Long> {
    boolean existsBySectionAndTitleIgnoreCase(PrefectPost.Section section, String title);
    Optional<PrefectPost> findBySectionAndTitleIgnoreCase(PrefectPost.Section section, String title);
}
