# AGENTS.md

## Build and Verification

- **Java version**: JDK 21 (configured via `maven.compiler.release` in `v4/pom.xml`).
- **Build tool**: Maven (`mvn`) or the repository root Maven Wrapper (`./mvnw`).

Run the following checks from the repository root before opening or updating a pull request. Every command mirrors `.github/workflows/guardrails.yml` and `.github/workflows/ci.yml`:

### 1. Pre-commit Hooks (File Hygiene, `gitleaks`, and `*.jar` Rejection)

Install hooks once per clone:

```bash
pre-commit install
```

Run all pre-commit hooks across the repository:

```bash
pre-commit run --all-files
```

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

### 4. Maven Quality & Test Verification (Spotless, Checkstyle, SpotBugs, Surefire)

Run full verification (compilation, unit tests, Spotless formatting check, Checkstyle, and SpotBugs):

```bash
mvn -B verify
```

Or using the Maven Wrapper (matching `.github/workflows/ci.yml`):

```bash
./mvnw -B test-compile verify
```

To automatically fix Java formatting drift detected by Spotless:

```bash
mvn spotless:apply
```

## Project Scope

- The root aggregator `pom.xml` defines shared plugin versions in `<pluginManagement>` and builds the active Maven module in `v4/`.
- Directories `v1/`, `v2/`, and `v3/` are legacy non-Maven versions and are outside the Maven build, though they are covered by pre-commit hooks, `gitleaks`, and the tracked-JAR check.
