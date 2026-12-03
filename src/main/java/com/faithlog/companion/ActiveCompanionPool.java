package com.faithlog.companion;

final class ActiveCompanionPool {
    private ActiveCompanionPool() {}

    static final String QUERY = """
        SELECT pool_version FROM companion_pool_versions
        WHERE active = true AND (
            starts_at IS NULL OR (starts_at <= :now AND :now < ends_at)
        )
        ORDER BY starts_at DESC NULLS LAST, pool_version DESC
        LIMIT 1
        """;
}
