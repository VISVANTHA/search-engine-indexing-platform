# Quality Tools

Shared quality pipeline for the Java Search Engine / Indexing Platform.

All tools analyze the **same** Maven project (`shared/`, `frontend_java/`, `backend_java/`, plus core packages compiled into backend). Configurations live in `quality/config/`. Reports land in `quality/reports/`.

## Tool runtime notes (application FE/BE unchanged)

| Tool | Documented tool runtime |
|------|-------------------------|
| CK | Java 17 |
| CPD | Java 8+ |
| Checkstyle | Java 21 preferred / 8+ |
| Git | OS git |
| JaCoCo | via Maven |
| OWASP Dependency-Check | Java 8+ |
| PIT | via Maven |
| PMD | Java 8+ |
| SpotBugs | Java 11+ for tool |
| Static-DU-JaCoCo-composite | Python 3 |
| diff-cover | Python 3 |

Never change Frontend/Backend application Java versions to satisfy a tool.

## Pipeline

See root `build.py` for the integrated ordered execution and failure propagation.
