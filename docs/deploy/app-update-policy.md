# 서버 기반 앱 업데이트 정책

GET /api/v1/app/update-policy?platform=android&buildNumber=99

인증 불필요. platform은 android/ios, buildNumber는 네이티브 빌드 양의 정수.
응답은 기존 ApiResponse envelope이며 data.updateRequired는 currentBuild < minimumBuild일 때만 true.
HTTP 200은 검사 성공을 뜻하며 업데이트 필요 여부는 data에서 확인한다. 잘못된 요청은 HTTP 400.
응답 Cache-Control: no-store. DB/Redis/Firebase 조회 없이 실행한다.

## 운영 환경변수

- FAITHLOG_ANDROID_MIN_BUILD (기본 0)
- FAITHLOG_IOS_MIN_BUILD (기본 0)

0은 해당 플랫폼 강제 업데이트 비활성화. 실제 공개 스토어에서 대상 사용자가 설치할 수 있는 빌드 번호만 지정한다.
Cloud Run 환경변수 변경은 새 revision을 생성하므로 트래픽 전환 후 반영된다.
롤백은 이전 최소 빌드 또는 0으로 변경한다. EAS 버전 문자열(예: 1.3.5)이 아니라 versionCode/buildNumber를 사용한다.
다중 revision 트래픽 분할 시 정책이 달라지지 않도록 주의한다.

## 클라이언트 연동

앱 최초 실행/foreground 복귀 시 인증 헤더 없이 검사하고, updateRequired=true이면 앱 본문을 표시하지 말고 storeUrl로 이동하는 업데이트 화면을 표시한다.
이 API가 없는 이전 앱은 자동으로 호출하지 않는다. 기존 API 요청에 빌드 번호가 없으므로 이번 변경은 기존 사용자 접근을 차단하지 않는다.
