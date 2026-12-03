CREATE TABLE bible_quiz_attempts (
    user_id bigint NOT NULL REFERENCES users(id),
    quiz_date date NOT NULL,
    difficulty varchar(10) NOT NULL CHECK (difficulty IN ('EASY', 'MEDIUM', 'HARD')),
    PRIMARY KEY (user_id, quiz_date)
);

CREATE TABLE bible_quiz_items (
    user_id bigint NOT NULL,
    quiz_date date NOT NULL,
    position integer NOT NULL CHECK (position BETWEEN 1 AND 10),
    question_id varchar(50) NOT NULL,
    deadline timestamp with time zone,
    outcome varchar(12) CHECK (outcome IN ('CORRECT', 'INCORRECT', 'SKIPPED', 'EXPIRED')),
    PRIMARY KEY (user_id, quiz_date, position),
    UNIQUE (user_id, quiz_date, question_id),
    FOREIGN KEY (user_id, quiz_date) REFERENCES bible_quiz_attempts(user_id, quiz_date)
);

CREATE INDEX bible_quiz_user_history ON bible_quiz_items (user_id, question_id);
