package com.faithlog.quiz;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

@Component
class BibleQuizBank {
    enum Level {
        EASY(12, 50), MEDIUM(20, 100), HARD(45, 200);

        final int seconds;
        final int points;

        Level(int seconds, int points) {
            this.seconds = seconds;
            this.points = points;
        }
    }

    private final Map<Level, List<Question>> levels = new EnumMap<>(Level.class);
    private final Map<String, Question> questions = new HashMap<>();

    BibleQuizBank(ObjectMapper mapper) throws IOException {
        for (Level level : Level.values()) {
            var path = "quiz/bible/" + level.name().toLowerCase(Locale.ROOT) + ".jsonl";
            var resource = new ClassPathResource(path);
            try (var reader = new BufferedReader(new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                var loaded = new java.util.ArrayList<Question>();
                while ((line = reader.readLine()) != null) {
                    var question = mapper.readValue(line, Question.class);
                    if (question.difficulty() != level || question.points() != level.points
                            || questions.putIfAbsent(question.id(), question) != null) {
                        throw new IllegalStateException("Invalid quiz question " + question.id());
                    }
                    loaded.add(question);
                }
                if (loaded.size() != 1000) {
                    throw new IllegalStateException("Incomplete quiz bank " + level);
                }
                levels.put(level, List.copyOf(loaded));
            }
        }
    }

    List<Question> questions(Level level) {
        return levels.get(level);
    }

    Question question(String id) {
        return Objects.requireNonNull(questions.get(id), "Missing quiz question " + id);
    }

    static boolean matches(String submitted, Part part) {
        if (submitted == null) return false;
        var response = normalize(submitted);
        return part.accepted().stream().map(BibleQuizBank::normalize).anyMatch(answer ->
            response.equals(answer) || response.equals(answer + "입니다")
                || response.equals(answer + "이에요") || response.equals(answer + "예요"));
    }

    private static String normalize(String input) {
        return Normalizer.normalize(input, Normalizer.Form.NFKC)
            .toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", "");
    }

    record Question(String id, Level difficulty, String format, int points, Source source,
                    String prompt, String excerpt, List<String> choices, Answer answer, String explanation) {}

    record Source(int bookNumber, int chapter, int verse, String text, String book) {}

    record Answer(Boolean correct, String word, Integer optionIndex, List<Part> parts) {}

    record Part(String example, List<String> accepted) {}
}
