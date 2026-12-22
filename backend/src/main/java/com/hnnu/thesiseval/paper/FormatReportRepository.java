package com.hnnu.thesiseval.paper;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface FormatReportRepository extends JpaRepository<FormatReportEntity, Long> {
    Optional<FormatReportEntity> findFirstByPaperIdOrderByVersionNoDesc(Long paperId);
    List<FormatReportEntity> findByPaperIdOrderByVersionNoDesc(Long paperId);
}