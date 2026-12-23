package com.smug.school.student;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StudentRepository extends JpaRepository<Student, Long> {

    @Query("""
            SELECT s FROM Student s
            WHERE CAST(:search AS string) IS NULL
               OR LOWER(s.firstName) LIKE LOWER(CONCAT('%', CAST(:search AS string), '%'))
               OR LOWER(s.lastName) LIKE LOWER(CONCAT('%', CAST(:search AS string), '%'))
            """)
    Page<Student> search(@Param("search") String search, Pageable pageable);
}
