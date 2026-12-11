package com.app.meridian.prefect;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PrefectPostRepository extends JpaRepository<PrefectPost, Long> {
    boolean existsBySectionAndTitleIgnoreCase(PrefectPost.Section section, String title);
}
