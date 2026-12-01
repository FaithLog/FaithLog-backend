package com.faithlog.quiz;

import com.faithlog.global.exception.BusinessException;
import com.faithlog.global.exception.ErrorCode;
import com.faithlog.points.PointWalletService;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BibleQuizService {
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final int QUESTIONS = 10;
    private final NamedParameterJdbcTemplate jdbc;
    private final PointWalletService wallet;
    private final BibleQuizBank bank;
    private final Clock clock;

    BibleQuizService(NamedParameterJdbcTemplate jdbc, PointWalletService wallet, BibleQuizBank bank, Clock clock) {
        this.jdbc = jdbc;
        this.wallet = wallet;
        this.bank = bank;
        this.clock = clock;
    }

    @Transactional
    public State status(long user) {
        wallet.lockAccount(user);
        return state(user, today());
    }

    @Transactional
    public State start(long user, BibleQuizBank.Level level) {
        wallet.lockAccount(user);
        var date = today();
        if (level == null) throw invalid();
        if (level(user, date) == null) {
            var history = jdbc.query("""
                SELECT question_id, max(quiz_date) FROM bible_quiz_items
                WHERE user_id = :user GROUP BY question_id
                """, Map.of("user", user), rs -> {
                    var seen = new java.util.HashMap<String, LocalDate>();
                    while (rs.next()) seen.put(rs.getString(1), rs.getObject(2, LocalDate.class));
                    return seen;
                });
            var candidates = new ArrayList<>(bank.questions(level));
            Collections.shuffle(candidates);
            candidates.sort(java.util.Comparator.comparing((BibleQuizBank.Question q) -> history.get(q.id()),
                java.util.Comparator.nullsFirst(java.util.Comparator.naturalOrder())));
            jdbc.update("""
                INSERT INTO bible_quiz_attempts (user_id, quiz_date, difficulty) VALUES (:user, :date, :level)
                """, Map.of("user", user, "date", date, "level", level.name()));
            for (int i = 0; i < QUESTIONS; i++) {
                jdbc.update("""
                    INSERT INTO bible_quiz_items (user_id, quiz_date, position, question_id)
                    VALUES (:user, :date, :position, :id)
                    """, Map.of("user", user, "date", date, "position", i + 1, "id", candidates.get(i).id()));
            }
        }
        return state(user, date);
    }

    @Transactional
    public OpenQuestion open(long user, LocalDate date, int position) {
        wallet.lockAccount(user);
        if (!today().equals(date)) throw invalid();
        var item = current(user, date);
        if (item == null || item.position() != position || item.deadline() != null) throw invalid();
        var question = bank.question(item.questionId());
        var now = clock.instant();
        var deadline = now.plusSeconds(question.difficulty().seconds);
        jdbc.update("""
            UPDATE bible_quiz_items SET deadline = :deadline
            WHERE user_id = :user AND quiz_date = :date AND position = :position
            """, Map.of("user", user, "date", date, "position", position,
                         "deadline", deadline.atOffset(ZoneOffset.UTC)));
        return new OpenQuestion(question.format(), question.prompt(), question.excerpt(), question.choices(), now, deadline);
    }

    @Transactional
    public State finish(long user, LocalDate date, int position, Submission submission) {
        wallet.lockAccount(user);
        if (!today().equals(date)) return state(user, today());
        var item = current(user, date);
        if (item == null || item.position() != position || item.deadline() == null) return state(user, date);
        var question = bank.question(item.questionId());
        String outcome;
        if (submission.skip()) outcome = "SKIPPED";
        else if (submission.expired() || !clock.instant().isBefore(item.deadline())) outcome = "EXPIRED";
        else outcome = correct(question, submission) ? "CORRECT" : "INCORRECT";
        jdbc.update("""
            UPDATE bible_quiz_items SET outcome = :outcome
            WHERE user_id = :user AND quiz_date = :date AND position = :position
            """, Map.of("user", user, "date", date, "position", position, "outcome", outcome));
        if ("CORRECT".equals(outcome)) {
            wallet.settle(user, question.points(), "bible-quiz:" + date + ":" + position);
        }
        return state(user, date);
    }

    private boolean correct(BibleQuizBank.Question question, Submission submission) {
        var answer = question.answer();
        return switch (question.difficulty()) {
            case EASY -> answer.correct().equals(submission.ox());
            case MEDIUM -> answer.optionIndex().equals(submission.option());
            case HARD -> submission.parts() != null && submission.parts().size() == 2
                && BibleQuizBank.matches(submission.parts().get(0), answer.parts().get(0))
                && BibleQuizBank.matches(submission.parts().get(1), answer.parts().get(1));
        };
    }

    private State state(long user, LocalDate date) {
        var level = level(user, date);
        if (level == null) return new State(date, null, 1, false, 0, List.of());
        var items = items(user, date);
        var current = items.stream().filter(item -> item.outcome() == null).findFirst().orElse(null);
        var reviews = items.stream().filter(item -> item.outcome() != null).map(item -> {
            var question = bank.question(item.questionId());
            var source = question.source();
            return new Review(item.position(), item.outcome(), question.excerpt(), question.explanation(),
                source.book() + " " + source.chapter() + ":" + source.verse(), source.text());
        }).toList();
        var points = (int) reviews.stream().filter(review -> "CORRECT".equals(review.outcome())).count() * level.points;
        return new State(date, level, current == null ? null : current.position(),
            current != null && current.deadline() != null, points, reviews);
    }

    private BibleQuizBank.Level level(long user, LocalDate date) {
        return jdbc.query("""
            SELECT difficulty FROM bible_quiz_attempts WHERE user_id = :user AND quiz_date = :date
            """, Map.of("user", user, "date", date), rs ->
                rs.next() ? BibleQuizBank.Level.valueOf(rs.getString(1)) : null);
    }

    private Item current(long user, LocalDate date) {
        return items(user, date).stream().filter(item -> item.outcome() == null).findFirst().orElse(null);
    }

    private List<Item> items(long user, LocalDate date) {
        return jdbc.query("""
            SELECT position, question_id, deadline, outcome FROM bible_quiz_items
            WHERE user_id = :user AND quiz_date = :date ORDER BY position
            """, Map.of("user", user, "date", date), (rs, row) -> {
                var deadline = rs.getObject("deadline", OffsetDateTime.class);
                return new Item(rs.getInt("position"), rs.getString("question_id"),
                    deadline == null ? null : deadline.toInstant(), rs.getString("outcome"));
            });
    }

    private LocalDate today() {
        return LocalDate.ofInstant(clock.instant(), SEOUL);
    }

    private BusinessException invalid() {
        return new BusinessException(ErrorCode.GLOBAL_VALIDATION_FAILED);
    }

    private record Item(int position, String questionId, Instant deadline, String outcome) {}

    public record Submission(Boolean ox, Integer option, List<String> parts, boolean skip, boolean expired) {}
    public record OpenQuestion(String format, String prompt, String excerpt, List<String> choices, Instant serverNow, Instant deadline) {}
    public record Review(int position, String outcome, String excerpt, String explanation, String reference, String sourceText) {}
    public record State(LocalDate date, BibleQuizBank.Level difficulty, Integer next, boolean active, int points, List<Review> reviews) {}
}
