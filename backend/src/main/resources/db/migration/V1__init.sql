-- Lycee management and timetable schema (PostgreSQL)
-- For MySQL: replace "GENERATED ALWAYS AS IDENTITY" with AUTO_INCREMENT
-- and remove the generate_series seed at the bottom.
-- The overlap rule on timetables (EXCLUDE constraint) is PostgreSQL only.

CREATE EXTENSION IF NOT EXISTS btree_gist;

-- =========================================================
-- Academic core
-- =========================================================

CREATE TABLE academic_years (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    label       VARCHAR(20) NOT NULL UNIQUE,          -- e.g. 2025-2026
    start_date  DATE NOT NULL,
    end_date    DATE NOT NULL,
    CHECK (end_date > start_date)
);

CREATE TABLE levels (
    id        BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name      VARCHAR(20) NOT NULL UNIQUE,            -- 1AS, 2AS, 3AS
    order_no  INT NOT NULL UNIQUE
);

CREATE TABLE streams (
    id    BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    code  VARCHAR(20) NOT NULL UNIQUE,
    name  VARCHAR(100) NOT NULL
);

CREATE TABLE subjects (
    id    BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    code  VARCHAR(20) NOT NULL UNIQUE,
    name  VARCHAR(100) NOT NULL
);

CREATE TABLE curriculum (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    level_id      BIGINT NOT NULL REFERENCES levels(id),
    stream_id     BIGINT NOT NULL REFERENCES streams(id),
    subject_id    BIGINT NOT NULL REFERENCES subjects(id),
    coefficient   NUMERIC(3,1) NOT NULL CHECK (coefficient > 0),
    weekly_hours  SMALLINT NOT NULL CHECK (weekly_hours > 0),
    UNIQUE (level_id, stream_id, subject_id)
);

CREATE TABLE rooms (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name       VARCHAR(50) NOT NULL UNIQUE,
    capacity   SMALLINT NOT NULL CHECK (capacity > 0),   -- information only, not checked by the solver
    room_type  VARCHAR(30) NOT NULL                    -- classroom, lab, computer_room, gym
);

CREATE TABLE classes (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name              VARCHAR(50) NOT NULL,           -- e.g. 2AS Math 1
    level_id          BIGINT NOT NULL REFERENCES levels(id),
    stream_id         BIGINT NOT NULL REFERENCES streams(id),
    academic_year_id  BIGINT NOT NULL REFERENCES academic_years(id),
    home_room_id      BIGINT REFERENCES rooms(id),       -- fixed room; empty for special cases
    capacity          SMALLINT CHECK (capacity > 0),
    UNIQUE (academic_year_id, name)
);

CREATE TABLE students (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    first_name   VARCHAR(100) NOT NULL,
    last_name    VARCHAR(100) NOT NULL,
    birth_date   DATE,
    birth_place  VARCHAR(100)
);

CREATE TABLE enrollments (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    student_id  BIGINT NOT NULL REFERENCES students(id),
    class_id    BIGINT NOT NULL REFERENCES classes(id),
    status      VARCHAR(20) NOT NULL DEFAULT 'active'
                CHECK (status IN ('active', 'passed', 'repeated', 'left')),
    UNIQUE (student_id, class_id)
);

CREATE TABLE teachers (
    id                 BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    first_name         VARCHAR(100) NOT NULL,
    last_name          VARCHAR(100) NOT NULL,
    email              VARCHAR(150) UNIQUE,
    subject_id         BIGINT NOT NULL REFERENCES subjects(id),  -- the one subject this teacher specializes in
    max_hours_per_day  SMALLINT CHECK (max_hours_per_day BETWEEN 1 AND 7),
    UNIQUE (id, subject_id)                                      -- needed by teaching_assignments
);

CREATE TABLE teaching_assignments (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    teacher_id  BIGINT NOT NULL,
    class_id    BIGINT NOT NULL REFERENCES classes(id),
    subject_id  BIGINT NOT NULL REFERENCES subjects(id),
    UNIQUE (class_id, subject_id),                    -- one teacher per subject per class
    -- a teacher can only be assigned to their own subject
    FOREIGN KEY (teacher_id, subject_id) REFERENCES teachers (id, subject_id)
);

CREATE TABLE terms (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    academic_year_id  BIGINT NOT NULL REFERENCES academic_years(id),
    term_no           SMALLINT NOT NULL CHECK (term_no BETWEEN 1 AND 3),
    start_date        DATE NOT NULL,
    end_date          DATE NOT NULL,
    CHECK (end_date > start_date),
    UNIQUE (academic_year_id, term_no)
);

CREATE TABLE assessments (
    id                      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    teaching_assignment_id  BIGINT NOT NULL REFERENCES teaching_assignments(id),
    term_id                 BIGINT NOT NULL REFERENCES terms(id),
    type                    VARCHAR(20) NOT NULL
                            CHECK (type IN ('devoir', 'composition')),
    held_on                 DATE
);

CREATE TABLE grades (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    assessment_id  BIGINT NOT NULL REFERENCES assessments(id),
    enrollment_id  BIGINT NOT NULL REFERENCES enrollments(id),
    score          NUMERIC(4,2) NOT NULL CHECK (score >= 0 AND score <= 20),
    UNIQUE (assessment_id, enrollment_id)
);

-- =========================================================
-- Scheduling
-- =========================================================

CREATE TABLE timetables (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name              VARCHAR(100) NOT NULL,
    academic_year_id  BIGINT NOT NULL REFERENCES academic_years(id),
    valid_from        DATE NOT NULL,
    valid_to          DATE,                              -- empty = until the end of the year
    status            VARCHAR(20) NOT NULL DEFAULT 'draft'
                      CHECK (status IN ('draft', 'published', 'archived')),
    created_at        TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CHECK (valid_to IS NULL OR valid_to >= valid_from),
    -- two published timetables of the same year cannot overlap in dates
    CONSTRAINT no_overlapping_published
        EXCLUDE USING gist (
            academic_year_id WITH =,
            daterange(valid_from, valid_to, '[]') WITH &&
        ) WHERE (status = 'published')
);

CREATE TABLE time_slots (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    day_no      SMALLINT NOT NULL CHECK (day_no BETWEEN 1 AND 5),   -- 1 = Sunday
    period_no   SMALLINT NOT NULL CHECK (period_no BETWEEN 1 AND 7),
    start_time  TIME NOT NULL,
    end_time    TIME NOT NULL,
    CHECK (end_time > start_time),
    UNIQUE (day_no, period_no)
);

CREATE TABLE lessons (
    id                      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    timetable_id            BIGINT NOT NULL REFERENCES timetables(id) ON DELETE CASCADE,
    teaching_assignment_id  BIGINT NOT NULL REFERENCES teaching_assignments(id),
    time_slot_id            BIGINT REFERENCES time_slots(id),   -- filled by the solver
    room_id                 BIGINT REFERENCES rooms(id),        -- filled by the solver
    locked                  BOOLEAN NOT NULL DEFAULT FALSE,
    UNIQUE (timetable_id, time_slot_id, room_id)
);

CREATE TABLE teacher_availability (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    teacher_id    BIGINT NOT NULL REFERENCES teachers(id),
    time_slot_id  BIGINT NOT NULL REFERENCES time_slots(id),
    available     BOOLEAN NOT NULL DEFAULT TRUE,
    UNIQUE (teacher_id, time_slot_id)
);

CREATE TABLE subject_room_requirements (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    subject_id  BIGINT NOT NULL REFERENCES subjects(id),
    room_type   VARCHAR(30) NOT NULL,
    UNIQUE (subject_id, room_type)
);

-- =========================================================
-- Indexes on foreign keys (PostgreSQL does not create them)
-- =========================================================

CREATE INDEX idx_classes_level           ON classes(level_id);
CREATE INDEX idx_classes_stream          ON classes(stream_id);
CREATE INDEX idx_classes_year            ON classes(academic_year_id);
CREATE INDEX idx_classes_home_room       ON classes(home_room_id);
CREATE INDEX idx_enrollments_class       ON enrollments(class_id);
CREATE INDEX idx_teachers_subject        ON teachers(subject_id);
CREATE INDEX idx_teaching_teacher        ON teaching_assignments(teacher_id);
CREATE INDEX idx_assessments_assignment  ON assessments(teaching_assignment_id);
CREATE INDEX idx_assessments_term        ON assessments(term_id);
CREATE INDEX idx_grades_enrollment       ON grades(enrollment_id);
CREATE INDEX idx_lessons_timetable       ON lessons(timetable_id);
CREATE INDEX idx_lessons_assignment      ON lessons(teaching_assignment_id);
CREATE INDEX idx_lessons_slot            ON lessons(time_slot_id);
CREATE INDEX idx_lessons_room            ON lessons(room_id);

-- =========================================================
-- Seed data
-- =========================================================

INSERT INTO levels (name, order_no) VALUES ('1AS', 1), ('2AS', 2), ('3AS', 3);

-- Streams (to be verified against the school's official list)
INSERT INTO streams (code, name) VALUES
    ('TC_ST',       'Tronc commun Sciences et Technologie'),
    ('TC_L',        'Tronc commun Lettres'),
    ('SCI_EXP',     'Sciences expérimentales'),
    ('MATH',        'Mathématiques'),
    ('GEST_ECO',    'Gestion et économie'),
    ('LETT_PHILO',  'Lettres et philosophie'),
    ('LANGUES',     'Langues étrangères'),
    ('TM_CIVIL',    'Technique mathématique - Génie civil'),
    ('TM_MECA',     'Technique mathématique - Génie mécanique'),
    ('TM_ELEC',     'Technique mathématique - Génie électrique'),
    ('TM_PROC',     'Technique mathématique - Génie des procédés');

-- 35 weekly time slots: 5 days x 7 periods (Sunday = 1)
INSERT INTO time_slots (day_no, period_no, start_time, end_time)
SELECT d, p.period_no, p.start_time, p.end_time
FROM generate_series(1, 5) AS d
CROSS JOIN (VALUES
    (1, TIME '08:00', TIME '09:00'),
    (2, TIME '09:00', TIME '09:55'),
    (3, TIME '10:05', TIME '11:00'),
    (4, TIME '11:00', TIME '12:00'),
    (5, TIME '13:00', TIME '14:00'),
    (6, TIME '14:00', TIME '15:00'),
    (7, TIME '15:00', TIME '16:00')
) AS p(period_no, start_time, end_time);
