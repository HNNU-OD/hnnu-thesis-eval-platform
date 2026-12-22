package com.hnnu.thesiseval.paper;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PaperRepository extends JpaRepository<PaperEntity, Long> {
    List<PaperEntity> findAllByOrderByUploadTimeDesc();
    List<PaperEntity> findByStudentNoOrderByUploadTimeDesc(String studentNo);
    List<PaperEntity> findByUploaderIdOrderByUploadTimeDesc(Long uploaderId);
    List<PaperEntity> findByStatusOrderByUploadTimeDesc(String status);
}