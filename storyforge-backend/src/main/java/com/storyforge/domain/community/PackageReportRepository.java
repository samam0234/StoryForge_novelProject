package com.storyforge.domain.community;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/** 패키지 검사 결과 저장소. 사용: PackageContinuityService */
public interface PackageReportRepository extends JpaRepository<PackageReport, Long> {

    Optional<PackageReport> findFirstByPackageWorkIdOrderByCreatedAtDescIdDesc(Long packageWorkId);
}
