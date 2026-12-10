package com.faithlog.global.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.faithlog.global.security.AccessTokenBlacklistChecker;
import com.faithlog.global.security.AccessTokenVersionChecker;
import com.faithlog.global.security.JwtProvider;
import com.faithlog.global.security.RestAuthenticationEntryPoint;
import com.faithlog.global.security.SecurityConfig;
import com.faithlog.global.security.SessionRevocationChecker;
import com.faithlog.global.service.AppUpdatePolicyService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = AppUpdateController.class, properties = {
	"faithlog.app-update.android-min-build=100",
	"faithlog.app-update.ios-min-build=50"
})
@Import({AppUpdatePolicyService.class, SecurityConfig.class, RestAuthenticationEntryPoint.class})
class AppUpdateControllerTest {

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private JwtProvider jwtProvider;

	@MockitoBean
	private AccessTokenBlacklistChecker accessTokenBlacklistChecker;

	@MockitoBean
	private AccessTokenVersionChecker accessTokenVersionChecker;

	@MockitoBean
	private SessionRevocationChecker sessionRevocationChecker;

	@Test
	void anonymous_old_android_build_gets_update_policy_without_cache() throws Exception {
		mockMvc.perform(get("/api/v1/app/update-policy")
				.param("platform", "android").param("buildNumber", "99"))
			.andExpect(status().isOk())
			.andExpect(header().string("Cache-Control", "no-store"))
			.andExpect(jsonPath("$.success").value(true))
			.andExpect(jsonPath("$.data.currentBuild").value(99))
			.andExpect(jsonPath("$.data.minimumBuild").value(100))
			.andExpect(jsonPath("$.data.updateRequired").value(true))
			.andExpect(jsonPath("$.data.storeUrl").value("https://play.google.com/store/apps/details?id=com.faithlog.app"));
	}

	@Test
	void current_ios_build_is_allowed() throws Exception {
		mockMvc.perform(get("/api/v1/app/update-policy")
				.param("platform", "ios").param("buildNumber", "50"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.updateRequired").value(false))
			.andExpect(jsonPath("$.data.minimumBuild").value(50));
	}

	@Test
	void missing_and_invalid_input_uses_common_error_envelope() throws Exception {
		mockMvc.perform(get("/api/v1/app/update-policy").param("platform", "android"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("GLOBAL_VALIDATION_FAILED"));
		mockMvc.perform(get("/api/v1/app/update-policy").param("platform", "android").param("buildNumber", "1.3.5"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("GLOBAL_VALIDATION_FAILED"));
	}

	@Test
	void unrelated_routes_still_require_authentication() throws Exception {
		mockMvc.perform(get("/api/v1/users/me")).andExpect(status().isUnauthorized());
	}
}
