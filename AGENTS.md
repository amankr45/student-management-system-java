# Contributor & Agent Instructions (`AGENTS.md`)

This repository contains the **Student Management System** across four versions (`v1`–`v4`), with `v4` managed as a Maven module built on Java 21.

- **Java version**: JDK 21 (configured via `maven.compiler.release` in `v4/pom.xml`).
- **Build tool**: Maven (`mvn`) or the repository root Maven Wrapper (`./mvnw`).

Run the following checks from the repository root before opening or updating a pull request. Every command mirrors `.github/workflows/guardrails.yml` and `.github/workflows/ci.yml`:

## Local Setup & Guardrails

### 1. Pre-commit Hooks (File Hygiene, `gitleaks`, and `*.jar` Rejection)

Install `pre-commit` once and enable the local Git hooks before committing changes:

```bash
pip install pre-commit
pre-commit install
```

Run all hooks manually against the repository at any time:

```bash
pre-commit run --all-files
```

Configured hooks enforce:
- File hygiene (`trailing-whitespace`, `end-of-file-fixer`, `check-yaml`, `check-xml`, `check-merge-conflict`, `check-added-large-files`, `detect-private-key`).
- Secret scanning via `gitleaks`.
- Rejection of staged `*.jar` binaries (`forbid-jar-files`).

### 2. Secret Scanning (`gitleaks`)

Run `gitleaks` directly against staged or working-tree changes:

```bash
gitleaks protect --staged --verbose --redact
```

### 3. Tracked JAR Binary Check

Verify that Git tracks no `*.jar` binaries:

```bash
test -z "$(git ls-files '*.jar')"
```

### 4. Code Formatting & Maven Quality Verification (Spotless, Checkstyle, SpotBugs, Surefire)

Apply Java formatting with Spotless (Google Java Format AOSP 4-space style):

```bash
./mvnw spotless:apply
```

Run full verification (compilation, unit tests, Spotless formatting check, strict Checkstyle, and SpotBugs):

```bash
mvn -B verify
```

Or using the Maven Wrapper (matching `.github/workflows/ci.yml`):

```bash
./mvnw -B verify
```

Both commands can also be run with a local `mvn` installation from the repository root or from the `v4/` directory.

### 3. Legacy Java Versions (`v1`, `v2`, `v3`)

Compile legacy non-Maven source trees into temporary directories with JDK 21 so the working tree stays clean:

```bash
# v1
out_dir="$(mktemp -d)" && javac --release 21 -d "$out_dir" v1/src/*.java && rm -rf "$out_dir"

# v2
out_dir="$(mktemp -d)" && javac --release 21 -d "$out_dir" v2/src/*.java && rm -rf "$out_dir"

# v3 (uses standard java.sql.* at compile time; PostgreSQL JDBC driver is only needed at runtime)
out_dir="$(mktemp -d)" && javac --release 21 -d "$out_dir" v3/src/*.java && rm -rf "$out_dir"
```

## Project Scope

- The root aggregator `pom.xml` builds the active Maven module in `v4/` (verified in CI by the `maven-v4` job).
- Directories `v1/`, `v2/`, and `v3/` are legacy non-Maven versions outside `pom.xml` that are verified in CI by the `legacy-javac` matrix job.

## Database Environment Variables (`v3` and `v4`)

Never hardcode database credentials in tracked files (`v4/src/main/resources/database.properties`, `v3/src/DatabaseConnection.java`, etc.). Export the following environment variables locally before running `v3` or `v4`:

```bash
export DB_URL="jdbc:postgresql://localhost:5434/student_management_system"
export DB_USERNAME="your_postgres_username"
export DB_PASSWORD="your_postgres_password"
```

- `DB_URL` is optional and defaults to `jdbc:postgresql://localhost:5434/student_management_system`.
- `DB_USERNAME` and `DB_PASSWORD` are required at runtime.
- Local `.env` / `.env.*` files are ignored by `.gitignore` and must not be committed.

## Binary Artifact Policy

- Do **not** commit `*.jar` archives to Git (ignored via `.gitignore` and blocked by `forbid-jar-files`).
- `v4` resolves the PostgreSQL JDBC driver automatically via Maven (`v4/pom.xml`).
- For `v3`, download the PostgreSQL JDBC driver externally into `v3/lib/` as documented in `v3/lib/README.md`.

## Project Scope

- The root aggregator `pom.xml` defines shared plugin versions in `<pluginManagement>` and builds the active Maven module in `v4/`.
- Directories `v1/`, `v2/`, and `v3/` are legacy non-Maven versions and are outside the Maven build, though they are covered by pre-commit hooks, `gitleaks`, and the tracked-JAR check.
