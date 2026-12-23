package com.smug.school.level;

import org.springframework.data.jpa.repository.JpaRepository;

public interface LevelRepository extends JpaRepository<Level, Long> {

    boolean existsByName(String name);

    boolean existsByNameAndIdNot(String name, Long id);

    boolean existsByOrderNo(Integer orderNo);

    boolean existsByOrderNoAndIdNot(Integer orderNo, Long id);

    // Referenced by SchoolClassRepository — but we check via SchoolClassRepository to avoid circular deps
}
