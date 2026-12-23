package com.smug.school.student;

import com.smug.school.enrollment.EnrollmentStatus;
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

    @Query("""
            SELECT s FROM Student s
            WHERE (CAST(:search AS string) IS NULL
                   OR LOWER(s.firstName) LIKE LOWER(CONCAT('%', CAST(:search AS string), '%'))
                   OR LOWER(s.lastName) LIKE LOWER(CONCAT('%', CAST(:search AS string), '%')))
              AND (
                    (:classId IS NULL AND :status IS NULL)
                    OR EXISTS (
                        SELECT 1 FROM Enrollment e
                        WHERE e.student = s
                          AND (:classId IS NULL OR e.schoolClass.id = :classId)
                          AND (:status IS NULL OR e.status = :status)
                    )
              )
            """)
    Page<Student> searchWithFilters(
            @Param("search") String search,
            @Param("classId") Long classId,
            @Param("status") EnrollmentStatus status,
            Pageable pageable
    );
}
