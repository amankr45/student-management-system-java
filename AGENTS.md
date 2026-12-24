# AGENTS.md

## Build and Verification

- **Java version**: JDK 21 (configured via `maven.compiler.release` in `v4/pom.xml`).
- **Build tool**: Use the repository root Maven Wrapper (`./mvnw`) so local and agent builds match CI without requiring a pre-installed `mvn` binary.

Run the following command from the repository root before opening or updating a pull request:

```bash
./mvnw -B test-compile verify
```

## Project Scope

- The root aggregator `pom.xml` builds the active Maven module in `v4/`.
- Directories `v1/`, `v2/`, and `v3/` are legacy non-Maven versions and are outside the Maven build and CI pipeline.
