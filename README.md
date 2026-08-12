# Java Search Engine / Indexing Platform

Minimal Lucene-based search and indexing platform with separated Frontend/Backend Java versions, shared models, and an integrated quality pipeline.

## Structure

- `shared/` — Document, SearchQuery, SearchResult, VersionInfo, BuildContext, AppConfig
- `frontend_java/` — HTML search UI + HTTP client (calls backend only)
- `backend_java/` — REST API, indexing, search orchestration
- `analysis/`, `indexing/`, `search/`, `documents/` — core IR packages compiled into backend
- `data/sample-documents.json` — small sample corpus
- `quality/` — shared configs, scripts, reports (CK, CPD, Checkstyle, Git, JaCoCo, OWASP, PIT, PMD, SpotBugs, composite, diff-cover)
- `build.py` / `build.sh` — full build + quality + search E2E

## Branches

Exactly 20 local branches of the form `Java_FE<fe>_BE<be>` (FE ≠ BE). See [docs/version-matrix.md](docs/version-matrix.md).

## JDK setup

Set toolchain homes (recommended):

```text
JAVA_HOME_8, JAVA_HOME_11, JAVA_HOME_17, JAVA_HOME_21, JAVA_HOME_25
```

Build reads the current git branch, parses FE/BE, and compiles:

- `shared` with `min(FE, BE)`
- `frontend_java` with FE
- `backend_java` with BE

## Build

```bash
python build.py
```

Pipeline: branch parse → toolchain check → Maven build/tests/JaCoCo → quality tools → index/search E2E → final report.

## Run (after package)

```bash
# Backend (example ports from config/search.properties)
java -Dsearch.branch=Java_FE8_BE11 -jar backend_java/target/backend_java-1.0.0-SNAPSHOT.jar --port 8080

# Frontend
java -Dsearch.branch=Java_FE8_BE11 -jar frontend_java/target/frontend_java-1.0.0-SNAPSHOT.jar --port 8081 --backend http://127.0.0.1:8080
```

Backend UI: `/ui`  
Frontend UI: `/`

## API

| Method | Path | Description |
|--------|------|-------------|
| GET | `/` | App status + versions + index |
| GET | `/health` | Health + version validation |
| GET | `/version` | Branch / FE / BE |
| POST | `/index` | Load samples and build index |
| POST | `/search` | Ranked search (`{"query":"java build"}`) |
| GET | `/documents/count` | Indexed document count |
