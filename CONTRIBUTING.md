# Contributing

Thank you for helping improve Uang Kas Management.

## Development Setup

1. Install Android Studio with Android SDK 37.
2. Clone the repository and open it in Android Studio.
3. Configure `local.properties` with the local Android SDK path.
4. Use an API 26+ emulator or device.
5. Run the `app` configuration or build from the project root:

   ```powershell
   .\gradlew.bat assembleDebug
   ```

## Before Opening a Pull Request

- Keep changes focused on the issue or feature.
- Do not modify application logic or dependencies unless the change explicitly requires it.
- Follow the existing Kotlin and Jetpack Compose style.
- Add or update unit tests for calculation or validation behavior.
- Run the relevant test suite:

  ```powershell
  .\gradlew.bat test
  ```

- Update documentation when behavior or setup steps change.
- Do not commit SDK paths, signing files, local database files, release APK/AAB files, or IDE cache data.

## Branching

Create a focused branch from the default branch:

```text
feature/<short-description>
fix/<short-description>
docs/<short-description>
```

Keep branch names lowercase and use hyphen-separated words.

## Commit Style

Write short, descriptive commit subjects that explain the result:

```text
Add member status filter
Fix arrears calculation for advance payments
Document Android setup steps
```

Use a blank line followed by a concise body when additional context is needed.

## Pull Request Guidelines

- Complete the pull request template.
- Link the related issue where applicable.
- Describe what changed and why.
- List the commands and tests run.
- Include screenshots or screen recordings for visible UI changes.
- Call out database migrations, configuration changes, or breaking behavior.
- Keep the diff small and avoid unrelated cleanup.
