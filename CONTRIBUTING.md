# Contributing to Monolith

Thank you for your interest in contributing to **Monolith**! Every bug report, feature suggestion, documentation improvement, and pull request helps make distraction-free studying better for everyone.

---

## Ways to Contribute

- **Report bugs** using the [Bug Report](https://github.com/Primeeex/Monolith/issues/new?template=bug_report.yml) issue template.
- **Suggest features or focus ideas** using the [Feature Request](https://github.com/Primeeex/Monolith/issues/new?template=feature_request.yml) template.
- **Submit pull requests** for bug fixes, accessibility improvements, translations, or new features.
- **Improve documentation** in `README.md` or inline KDoc comments.

---

## Development Setup

### Prerequisites
- **Android Studio** (Ladybug or newer recommended)
- **JDK 21** (required for AGP 9.1 and Robolectric Android SDK 36 tests; app bytecode targets Java 11)
- **Android SDK 36.1** (`minSdk = 24`, `targetSdk = 36`)
- **Gradle 9.3.1** (defined in `gradle/wrapper/gradle-wrapper.properties`)

### Running Locally
1. Fork [Primeeex/Monolith](https://github.com/Primeeex/Monolith) and clone the repository:
   ```bash
   git clone https://github.com/Primeeex/Monolith.git
   cd Monolith
   ```
2. Generate the local debug keystore if it does not already exist:
   ```bash
   base64 --decode debug.keystore.base64 > debug.keystore
   ```
3. Build the debug APK:
   ```bash
   gradle :app:assembleDebug
   ```
4. Run unit & Robolectric tests:
   ```bash
   gradle :app:testDebugUnitTest
   ```

---

## Coding Guidelines

- **Kotlin & Jetpack Compose**: Use Kotlin exclusively and Material Design 3 Compose components.
- **Architecture**: Follow MVVM (`ViewModel` + `StateFlow` / `collectAsStateWithLifecycle`) and keep persistence cleanly inside `data/` (`Room` and `DataStore`).
- **Theming**: Use `MaterialTheme.colorScheme` tokens from `ui/theme/` instead of hardcoded hex colors in Composables.
- **Accessibility & Testability**:
  - Maintain a minimum `48.dp` touch target for interactive controls.
  - Provide meaningful `contentDescription` values for non-decorative icons and images.
  - Assign unique `snake_case` `Modifier.testTag(...)` identifiers to primary interactive elements.
- **Privacy & Play Policy**:
  - Never add hidden analytics, ad SDKs, or unnecessary broad permissions (such as `SCHEDULE_EXACT_ALARM` or broad storage permissions).
  - Never commit secrets, `.env`, `google-services.json`, or upload keystores (`*.jks`).

---

## Pull Request Process

1. Create a focused feature branch from `main` (e.g. `feat/study-widget` or `fix/overlay-insets`).
2. Keep commits clear and concise (Conventional Commits such as `feat:`, `fix:`, `docs:`, `refactor:` are appreciated).
3. Ensure `:app:assembleDebug` and `:app:testDebugUnitTest` pass cleanly.
4. Open a [Pull Request](https://github.com/Primeeex/Monolith/pulls) filling out the PR template and describing the change and how you tested it.

By contributing, you agree that your contributions will be licensed under the project's [MIT License](LICENSE).
