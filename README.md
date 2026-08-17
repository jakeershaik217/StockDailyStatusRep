# StockDailyStatusRep

A Java/Gradle automation project for collecting stock information, calculating percentage movement, and optionally sending an HTML daily report.

## What was wrong

The original project used an old Gradle 7.x build, duplicated obsolete dependencies, Selenium 2/3-era artifacts, TestNG 6.x, and hard-coded encrypted SMTP credentials in test code. The original README also did not document how to run the project.

## Current baseline

- Gradle 9.1 wrapper
- Java 17 toolchain
- Maven Central
- Current TestNG and Rest Assured baselines
- Selenium/POI/PDFBox dependencies modernized where they remain required
- Email delivery disabled by default
- SMTP credentials supplied through environment variables only
- Test tasks exposed through Gradle

## Run

```bash
./gradlew test
./gradlew DailyRun
```

Email is disabled by default. To enable it:

```bash
STOCK_REPORT_SMTP_USERNAME='user@example.com' \
STOCK_REPORT_SMTP_PASSWORD='secret' \
STOCK_REPORT_RECIPIENTS='recipient@example.com' \
./gradlew DailyRun -Dmail.enabled=true
```

Optional SMTP variables:

- `STOCK_REPORT_SMTP_HOST` (default `smtp.office365.com`)
- `STOCK_REPORT_SMTP_PORT` (default `587`)

Never commit SMTP credentials, API keys, cookies, or access tokens.

## Validation

The complete runtime behavior still needs to be validated by GitHub Actions because the project uses external stock-data endpoints and project-specific helper classes.
