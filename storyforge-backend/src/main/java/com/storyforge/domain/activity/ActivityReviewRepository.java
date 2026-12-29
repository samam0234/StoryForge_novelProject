package com.storyforge.domain.activity;

import org.springframework.data.jpa.repository.JpaRepository;

/** 작업 전후 본문 저장소. 사용: ActivityService */
public interface ActivityReviewRepository extends JpaRepository<ActivityReview, Long> {
}
