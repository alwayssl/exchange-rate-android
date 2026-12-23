# 오늘의 환율 (Android 환율 계산기)

엔화(JPY), 미국 달러(USD), 유로화(EUR), 호주 달러(AUD)와 대한민국 원(KRW)을 오늘 날짜 기준 환율로 간편하게 변환하는 Android 앱입니다.

## 주요 기능

- **외화 → 한화 계산**: USD, JPY, EUR, AUD 중 선택하고 금액을 입력하면 즉시 원화(KRW)로 변환됩니다.
  - 일본 엔화는 한국 표준 표기에 맞춰 **100엔 기준 환율**을 표시합니다.
- **한화 → 외화 (4개국 동시 계산)**: 원화 금액을 한 번만 입력하면 **미국 달러, 일본 엔, 유로, 호주 달러** 결과를 한 화면에서 동시에 확인합니다.
- **항상 오늘 날짜 기준 환율 적용**:
  - 앱 실행 시 및 백그라운드에서 돌아올 때(`ON_RESUME`) 오늘 날짜(`yyyy-MM-dd`) 여부를 확인하여 자동으로 최신 환율을 불러옵니다.
  - 상단 새로고침 버튼과 **아래로 당겨서 새로고침(Pull-to-Refresh)**을 지원합니다.
  - 제공처의 일자 갱신 전일 경우 1시간마다 자동으로 다시 확인합니다.
  - 오프라인 상태일 때는 저장된 최근 환율을 사용하고, 기준 날짜와 안내 배너를 명확히 표시합니다.
- **편의 기능**:
  - 통화별 빠른 금액 버튼 (`1만`, `5만`, `10만`, `100만` / 외화 프리셋)
  - 결과 금액 원터치 복사
  - 계산 결과 금액을 유지한 채 반대 방향 계산으로 전환
  - 라이트 / 다크 모드 자동 지원

## 환율 데이터 출처 (API 키 불필요)

1. **기본**: [ExchangeRate-API Open Access](https://open.er-api.com/v6/latest/USD) — 일일 업데이트, USD 기준 교차 환율 계산으로 소수 정밀도 확보
2. **백업**: [Frankfurter API](https://api.frankfurter.dev/v1/latest?base=EUR&symbols=KRW,JPY,USD,AUD) — 중앙은행 기준 환율

## 프로젝트 구조

```
ExchangeRateApp/
├── app/src/main/java/com/example/exchangerate/
│   ├── MainActivity.kt
│   ├── data/
│   │   ├── Currency.kt               # USD, JPY, EUR, AUD 메타데이터
│   │   ├── ExchangeRates.kt          # 환율 및 기준 날짜 모델
│   │   ├── ExchangeRateParser.kt     # API JSON 파서, 캐시 직렬화, 날짜 갱신 판별
│   │   ├── CurrencyCalculator.kt     # 정밀 환율 계산 및 한국식 숫자 포맷
│   │   └── ExchangeRateRepository.kt # HTTPS 호출 및 SharedPreferences 캐싱
│   └── ui/
│       ├── ExchangeRateViewModel.kt  # 상태 관리 및 자동 갱신
│       ├── ExchangeRateScreen.kt     # Jetpack Compose UI
│       └── theme/Theme.kt            # Material 3 라이트/다크 테마
└── app/src/test/java/com/example/exchangerate/
    └── ExchangeRateLogicTest.kt      # 파싱/계산/날짜 판별 단위 테스트
```

## 빌드 및 테스트

Android Studio에서 `ExchangeRateApp` 폴더를 열거나 터미널에서 아래 명령어를 실행하세요.

```bash
# 단위 테스트 실행
./gradlew testDebugUnitTest

# 디버그 APK 빌드
./gradlew assembleDebug
```

빌드된 APK 위치: `app/build/outputs/apk/debug/app-debug.apk`
