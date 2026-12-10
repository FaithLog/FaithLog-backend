package com.faithlog.global.service;

import com.faithlog.global.exception.BusinessException;
import com.faithlog.global.exception.ErrorCode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class AppUpdatePolicyService {

	private static final long MAX_SAFE_BUILD = 9_007_199_254_740_991L;
	private static final String ANDROID_STORE = "https://play.google.com/store/apps/details?id=com.faithlog.app";
	private static final String IOS_STORE = "https://apps.apple.com/app/id6784053598";

	private final long androidMinimumBuild;
	private final long iosMinimumBuild;

	public AppUpdatePolicyService(
		@Value("${faithlog.app-update.android-min-build:0}") long androidMinimumBuild,
		@Value("${faithlog.app-update.ios-min-build:0}") long iosMinimumBuild
	) {
		this.androidMinimumBuild = validateMinimum(androidMinimumBuild);
		this.iosMinimumBuild = validateMinimum(iosMinimumBuild);
	}

	public UpdatePolicy check(String platform, String buildNumber) {
		long minimumBuild;
		String storeUrl;
		if ("android".equals(platform)) {
			minimumBuild = androidMinimumBuild;
			storeUrl = ANDROID_STORE;
		} else if ("ios".equals(platform)) {
			minimumBuild = iosMinimumBuild;
			storeUrl = IOS_STORE;
		} else {
			throw new BusinessException(ErrorCode.GLOBAL_VALIDATION_FAILED, "platform은 android 또는 ios여야 합니다.");
		}

		long currentBuild = parseBuild(buildNumber);
		return new UpdatePolicy(platform, currentBuild, minimumBuild, currentBuild < minimumBuild,
			storeUrl, "업데이트가 필요합니다", "안정적인 서비스 이용을 위해 최신 버전으로 업데이트해 주세요.");
	}

	private static long parseBuild(String value) {
		if (value != null && value.matches("[1-9][0-9]{0,15}")) {
			long build = Long.parseLong(value);
			if (build <= MAX_SAFE_BUILD) {
				return build;
			}
		}
		throw new BusinessException(ErrorCode.GLOBAL_VALIDATION_FAILED, "buildNumber는 양의 정수 빌드 번호여야 합니다.");
	}

	private static long validateMinimum(long build) {
		if (build < 0 || build > MAX_SAFE_BUILD) {
			throw new IllegalArgumentException("App update minimum build must be a non-negative safe integer");
		}
		return build;
	}

	public record UpdatePolicy(
		String platform,
		long currentBuild,
		long minimumBuild,
		boolean updateRequired,
		String storeUrl,
		String title,
		String message
	) {
	}
}
