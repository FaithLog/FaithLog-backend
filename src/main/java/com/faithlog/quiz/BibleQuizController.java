package com.faithlog.quiz;

import com.faithlog.global.response.ApiResponse;
import com.faithlog.global.security.AuthenticatedUser;
import java.time.LocalDate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/points/me/bible-quiz")
public class BibleQuizController {
    private final BibleQuizService quiz;

    public BibleQuizController(BibleQuizService quiz) {
        this.quiz = quiz;
    }

    @GetMapping
    public ApiResponse<BibleQuizService.State> status(@AuthenticationPrincipal AuthenticatedUser user) {
        return ApiResponse.success(quiz.status(user.userId()));
    }

    @PostMapping
    public ApiResponse<BibleQuizService.State> start(@AuthenticationPrincipal AuthenticatedUser user, @RequestBody Start start) {
        return ApiResponse.success(quiz.start(user.userId(), start.difficulty()));
    }

    @PostMapping("/{date}/{position}/open")
    public ApiResponse<BibleQuizService.OpenQuestion> open(@AuthenticationPrincipal AuthenticatedUser user,
                                                          @PathVariable LocalDate date, @PathVariable int position) {
        return ApiResponse.success(quiz.open(user.userId(), date, position));
    }

    @PostMapping("/{date}/{position}/finish")
    public ApiResponse<BibleQuizService.State> finish(@AuthenticationPrincipal AuthenticatedUser user,
                                                     @PathVariable LocalDate date, @PathVariable int position,
                                                     @RequestBody BibleQuizService.Submission submission) {
        return ApiResponse.success(quiz.finish(user.userId(), date, position, submission));
    }

    public record Start(BibleQuizBank.Level difficulty) {}
}
