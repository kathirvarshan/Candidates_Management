--liquibase formatted sql

--changeset candidates:001-create-tables
CREATE TABLE candidates (
    id                       BIGINT        NOT NULL AUTO_INCREMENT,
    uuid                     CHAR(36)      NOT NULL,
    first_name               VARCHAR(100)  NOT NULL,
    last_name                VARCHAR(100)  NULL,
    email                    VARCHAR(254)  NOT NULL,
    mobile_no                VARCHAR(20)   NULL,
    photo_key                VARCHAR(512)  NULL,
    address                  VARCHAR(250)  NULL,
    city                     VARCHAR(100)  NULL,
    country                  CHAR(2)       NULL,
    -- JSON array of skill ids, e.g. [7,12,45]. A read copy; candidate_skills is the source of truth.
    skills                   VARCHAR(10000) CHARACTER SET ascii NOT NULL,
    summary                  VARCHAR(2500) NULL,
    current_title            VARCHAR(256)  NULL,
    current_company          VARCHAR(256)  NULL,
    total_experience_months  INT           NULL,
    notice_period_days       INT           NULL,
    status                   VARCHAR(20)   NOT NULL,
    current_ctc_amount       BIGINT        NULL,
    current_ctc_currency     CHAR(3)       NULL,
    current_ctc_duration     VARCHAR(10)   NULL,
    expected_ctc_amount      BIGINT        NULL,
    expected_ctc_currency    CHAR(3)       NULL,
    expected_ctc_duration    VARCHAR(10)   NULL,
    linkedin_url             VARCHAR(250)  NULL,
    created_time             BIGINT        NOT NULL,
    modified_time            BIGINT        NOT NULL,
    version                  INT           NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_candidates_uuid (uuid),
    UNIQUE KEY uk_candidates_email (email)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE skills (
    id    BIGINT       NOT NULL AUTO_INCREMENT,
    name  VARCHAR(50)  NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_skills_name (name)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- The (skill_id, candidate_id) index serves the skills filter and the skill_id foreign key.
-- InnoDB creates the index for the candidate_id foreign key by itself.
CREATE TABLE candidate_skills (
    id            BIGINT NOT NULL AUTO_INCREMENT,
    candidate_id  BIGINT NOT NULL,
    skill_id      BIGINT NOT NULL,
    PRIMARY KEY (id),
    KEY idx_candidate_skills_skill_candidate (skill_id, candidate_id),
    CONSTRAINT fk_candidate_skills_candidate FOREIGN KEY (candidate_id) REFERENCES candidates (id) ON DELETE CASCADE,
    CONSTRAINT fk_candidate_skills_skill FOREIGN KEY (skill_id) REFERENCES skills (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE work_experience (
    id             BIGINT        NOT NULL AUTO_INCREMENT,
    uuid           CHAR(36)      NOT NULL,
    candidate_id   BIGINT        NOT NULL,
    company_name   VARCHAR(256)  NOT NULL,
    job_title      VARCHAR(256)  NOT NULL,
    location       VARCHAR(256)  NULL,
    job_type       VARCHAR(20)   NULL,
    work_summary   VARCHAR(2500) NULL,
    start_date     BIGINT        NOT NULL,
    end_date       BIGINT        NULL,
    work_status    VARCHAR(20)   NOT NULL,
    created_time   BIGINT        NOT NULL,
    modified_time  BIGINT        NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_work_experience_uuid (uuid),
    CONSTRAINT fk_work_experience_candidate FOREIGN KEY (candidate_id) REFERENCES candidates (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE education_details (
    id                BIGINT        NOT NULL AUTO_INCREMENT,
    uuid              CHAR(36)      NOT NULL,
    candidate_id      BIGINT        NOT NULL,
    institute_name    VARCHAR(256)  NOT NULL,
    department        VARCHAR(256)  NULL,
    degree            VARCHAR(256)  NOT NULL,
    degree_type       VARCHAR(20)   NULL,
    start_date        BIGINT        NOT NULL,
    end_date          BIGINT        NULL,
    education_status  VARCHAR(20)   NOT NULL,
    created_time      BIGINT        NOT NULL,
    modified_time     BIGINT        NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_education_details_uuid (uuid),
    CONSTRAINT fk_education_details_candidate FOREIGN KEY (candidate_id) REFERENCES candidates (id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;
