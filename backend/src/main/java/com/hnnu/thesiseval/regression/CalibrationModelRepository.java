package com.hnnu.thesiseval.regression;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CalibrationModelRepository extends JpaRepository<CalibrationModelEntity, Long> {
    Optional<CalibrationModelEntity> findFirstByActiveTrueOrderByIdDesc();
    List<CalibrationModelEntity> findAllByOrderByIdDesc();
}