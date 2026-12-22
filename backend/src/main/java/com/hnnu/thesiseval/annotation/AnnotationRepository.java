package com.hnnu.thesiseval.annotation;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AnnotationRepository extends JpaRepository<AnnotationEntity, Long> {
    Optional<AnnotationEntity> findByPaperId(Long paperId);
}