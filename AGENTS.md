# AGENTS.md

## Build and Verification

- **Java version**: JDK 21 (configured via `maven.compiler.release` in `v4/pom.xml`).
- **Build tool**: Use the repository root Maven Wrapper (`./mvnw`) so local and agent builds match CI without requiring a pre-installed `mvn` binary.

Run the following command from the repository root before opening or updating a pull request:

```bash
./mvnw -B test-compile verify
```

### Legacy Java Versions (`v1`, `v2`, `v3`)

Compile legacy non-Maven source trees into temporary directories with JDK 21 so the working tree stays clean:

```bash
# v1
out_dir="$(mktemp -d)" && javac --release 21 -d "$out_dir" v1/src/*.java && rm -rf "$out_dir"

# v2
out_dir="$(mktemp -d)" && javac --release 21 -d "$out_dir" v2/src/*.java && rm -rf "$out_dir"

# v3 (requires the bundled PostgreSQL JDBC driver)
out_dir="$(mktemp -d)" && javac --release 21 -cp v3/lib/postgresql-42.7.11.jar -d "$out_dir" v3/src/*.java && rm -rf "$out_dir"
```

## Project Scope

- The root aggregator `pom.xml` builds the active Maven module in `v4/` (verified in CI by the `maven-v4` job).
- Directories `v1/`, `v2/`, and `v3/` are legacy non-Maven versions outside `pom.xml` that are verified in CI by the `legacy-javac` matrix job.
