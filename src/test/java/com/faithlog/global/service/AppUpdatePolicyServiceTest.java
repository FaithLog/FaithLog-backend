package com.faithlog.global.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.faithlog.global.exception.BusinessException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class AppUpdatePolicyServiceTest {

	private final AppUpdatePolicyService service = new AppUpdatePolicyService(100, 50);

	@Test
	void compares_native_builds_and_keeps_platforms_independent() {
		assertThat(service.check("android", "99").updateRequired()).isTrue();
		assertThat(service.check("android", "100").updateRequired()).isFalse();
		assertThat(service.check("android", "101").updateRequired()).isFalse();
		assertThat(service.check("ios", "49").updateRequired()).isTrue();
		assertThat(service.check("ios", "50").updateRequired()).isFalse();
		assertThat(service.check("ios", "99").updateRequired()).isFalse();
		assertThat(service.check("android", "99").storeUrl()).contains("com.faithlog.app");
		assertThat(service.check("ios", "49").storeUrl()).contains("id6784053598");
	}

	@Test
	void zero_disables_the_policy_without_affecting_valid_builds() {
		assertThat(new AppUpdatePolicyService(0, 0).check("android", "1").updateRequired()).isFalse();
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = {"0", "-1", "01", "1.3.5", "1e3", " 100", "9007199254740992", "99999999999999999999"})
	void rejects_invalid_builds(String build) {
		assertThatThrownBy(() -> service.check("android", build)).isInstanceOf(BusinessException.class);
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = {"web", "ANDROID", "unknown"})
	void rejects_unsupported_platforms(String platform) {
		assertThatThrownBy(() -> service.check(platform, "99")).isInstanceOf(BusinessException.class);
	}

	@Test
	void rejects_invalid_operator_configuration_at_startup() {
		assertThatThrownBy(() -> new AppUpdatePolicyService(-1, 0)).isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> new AppUpdatePolicyService(0, 9007199254740992L)).isInstanceOf(IllegalArgumentException.class);
	}
}
