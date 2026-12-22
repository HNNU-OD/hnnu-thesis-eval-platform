package com.hnnu.thesiseval.paper;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ContentReportRepository extends JpaRepository<ContentReportEntity, Long> {
    Optional<ContentReportEntity> findFirstByPaperIdOrderByVersionNoDesc(Long paperId);
    List<ContentReportEntity> findByPaperIdOrderByVersionNoDesc(Long paperId);
}