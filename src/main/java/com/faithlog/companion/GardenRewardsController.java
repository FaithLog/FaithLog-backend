package com.faithlog.companion;

import com.faithlog.global.exception.BusinessException;
import com.faithlog.global.exception.ErrorCode;
import com.faithlog.global.response.ApiResponse;
import com.faithlog.global.security.AuthenticatedUser;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/companions/me/garden/rewards")
public class GardenRewardsController {
    private final NamedParameterJdbcTemplate jdbc;

    public GardenRewardsController(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public ApiResponse<Rewards> inventory(@AuthenticationPrincipal AuthenticatedUser user) {
        return ApiResponse.success(readRewards(user.userId()));
    }

    @PutMapping("/background")
    @Transactional
    public ApiResponse<Rewards> selectBackground(@AuthenticationPrincipal AuthenticatedUser user,
            @RequestBody BackgroundRequest request) {
        var params = new MapSqlParameterSource("user", user.userId()).addValue("background", request.id());
        if (request.id() != null && !Boolean.TRUE.equals(jdbc.queryForObject("""
            SELECT EXISTS (SELECT 1 FROM garden_reward_items
                WHERE user_id = :user AND item_id = :background AND item_kind = 'BACKGROUND')
            """, params, Boolean.class))) {
            throw new BusinessException(ErrorCode.COMPANION_NOT_OWNED);
        }
        jdbc.update("""
            INSERT INTO garden_reward_settings(user_id, background_id) VALUES (:user, :background)
            ON CONFLICT (user_id) DO UPDATE SET background_id = EXCLUDED.background_id
            """, params);
        return ApiResponse.success(readRewards(user.userId()));
    }

    @GetMapping("/animals/{id}")
    @Transactional(readOnly = true)
    public ApiResponse<Bond> bond(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id) {
        return ApiResponse.success(readBond(user.userId(), id));
    }

    @PutMapping("/animals/{id}")
    @Transactional
    public ApiResponse<Bond> rename(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id,
            @RequestBody NicknameRequest request) {
        var nickname = request.nickname() == null ? "" : request.nickname().strip();
        if (nickname.length() > 32 || nickname.codePoints().anyMatch(Character::isISOControl)) {
            throw new BusinessException(ErrorCode.GLOBAL_VALIDATION_FAILED);
        }
        var params = new MapSqlParameterSource("user", user.userId()).addValue("id", id)
                .addValue("nickname", nickname.isEmpty() ? null : nickname);
        if (jdbc.update("""
            UPDATE companion_instances SET nickname = :nickname
            WHERE user_id = :user AND id = :id AND affection_peak >= 30 AND design_id <> 'jesus:miracle'
            """, params) != 1) throw new BusinessException(ErrorCode.COMPANION_NOT_OWNED);
        return ApiResponse.success(readBond(user.userId(), id));
    }

    private Rewards readRewards(long user) {
        var params = Map.of("user", user);
        var items = jdbc.query("""
            SELECT item_id, item_kind FROM garden_reward_items WHERE user_id = :user ORDER BY item_id
            """, params, (rs, n) -> new Item(rs.getString(1), rs.getString(2)));
        var supplies = jdbc.queryForObject("""
            SELECT count(*) FILTER (WHERE mission_code LIKE 'WEEKLY%'),
                   count(*) FILTER (WHERE mission_code LIKE 'MONTHLY%')
            FROM mission_claims WHERE user_id = :user
            """, params, (rs, n) -> new Supplies(rs.getLong(1), rs.getLong(2)));
        var settings = jdbc.query("""
            SELECT background_id FROM garden_reward_settings WHERE user_id = :user
            """, params, (rs, n) -> rs.getString(1));
        return new Rewards(items, supplies, settings.isEmpty() ? null : settings.getFirst());
    }

    private Bond readBond(long user, UUID id) {
        var bonds = jdbc.query("""
            SELECT affection_peak,nickname FROM companion_instances
            WHERE user_id = :user AND id = :id AND design_id <> 'jesus:miracle'
            """, Map.of("user", user, "id", id), (rs, n) -> new Bond(rs.getInt(1), rs.getString(2)));
        if (bonds.isEmpty()) throw new BusinessException(ErrorCode.COMPANION_NOT_OWNED);
        return bonds.getFirst();
    }

    public record Item(String id, String kind) {}
    public record Supplies(long snacks, long craftMaterials) {}
    public record Rewards(List<Item> items, Supplies supplies, String backgroundId) {}
    public record Bond(int peak, String nickname) {}
    public record NicknameRequest(String nickname) {}
    public record BackgroundRequest(String id) {}
}
