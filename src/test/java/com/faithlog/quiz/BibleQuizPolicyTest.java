package com.faithlog.quiz;

import static org.assertj.core.api.Assertions.assertThat;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.junit.jupiter.api.Test;

class BibleQuizPolicyTest {
    @Test
    void loadsTheQuestionBankAndExplanations() throws Exception {
        var bank = new BibleQuizBank(new ObjectMapper());
        for (var level : BibleQuizBank.Level.values()) {
            assertThat(bank.questions(level)).hasSize(1000).allSatisfy(question -> {
                assertThat(question.points()).isEqualTo(level.points);
                assertThat(question.explanation()).isNotBlank();
                assertThat(question.source().text()).isNotBlank();
            });
        }
    }

    @Test
    void usesDifficultySpecificDeadlines() {
        assertThat(BibleQuizBank.Level.EASY.seconds).isEqualTo(12);
        assertThat(BibleQuizBank.Level.MEDIUM.seconds).isEqualTo(20);
        assertThat(BibleQuizBank.Level.HARD.seconds).isEqualTo(45);
    }

    @Test
    void acceptsMeaningfulAliasesAndFormattingWithoutAcceptingNegation() {
        var part = new BibleQuizBank.Part("애굽", List.of("애굽", "이집트"));
        assertThat(BibleQuizBank.matches("이 집 트입니다.", part)).isTrue();
        assertThat(BibleQuizBank.matches("이집트가 아닙니다.", part)).isFalse();
        assertThat(BibleQuizBank.matches("이집트 또는 로마", part)).isFalse();
    }
}
