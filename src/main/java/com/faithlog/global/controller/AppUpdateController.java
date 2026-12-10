package com.faithlog.global.controller;

import com.faithlog.global.response.ApiResponse;
import com.faithlog.global.service.AppUpdatePolicyService;
import com.faithlog.global.service.AppUpdatePolicyService.UpdatePolicy;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/app")
public class AppUpdateController {

	private final AppUpdatePolicyService updatePolicyService;

	public AppUpdateController(AppUpdatePolicyService updatePolicyService) {
		this.updatePolicyService = updatePolicyService;
	}

	@GetMapping("/update-policy")
	public ResponseEntity<ApiResponse<UpdatePolicy>> check(
		@RequestParam(name = "platform", required = false) String platform,
		@RequestParam(name = "buildNumber", required = false) String buildNumber
	) {
		return ResponseEntity.ok()
			.cacheControl(CacheControl.noStore())
			.body(ApiResponse.success(updatePolicyService.check(platform, buildNumber)));
	}
}
