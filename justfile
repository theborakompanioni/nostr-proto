# This justfile requires https://github.com/casey/just

# Load environment variables from `.env` file.
set dotenv-load
# Fail the script if the env file is not found.
set dotenv-required

project_dir := justfile_directory()

# print available targets
[group("project-agnostic")]
default:
    @just --list --justfile {{justfile()}}

# evaluate and print all just variables
[group("project-agnostic")]
evaluate:
    @just --evaluate

# print system information such as OS and architecture
[group("project-agnostic")]
system-info:
    @echo "architecture: {{arch()}}"
    @echo "os: {{os()}}"
    @echo "os family: {{os_family()}}"

# clean (remove) the build artifacts
[group("development")]
clean:
    @./gradlew clean

# compile the project
[group("development")]
build:
    @./gradlew build -x test -x jacocoTestCoverageVerification

# list dependency tree of this project
[group("development")]
dependencies:
    @./gradlew dependencyTree

# run unit tests
[group("development")]
test:
    @./gradlew test

# run integration tests
[group("development")]
test-integration:
    @./gradlew integrationTest --rerun

# run end-to-end tests
[group("development")]
test-e2e:
    @./gradlew e2eTest --rerun

# run all tests
[group("development")]
test-all:
    @# `--rerun` only applies to the last task selector, so force re-execution of the whole (small) graph
    @./gradlew test integrationTest e2eTest --rerun-tasks

# run unit tests, generate jacoco coverage report and verify minimum coverage
[group("development")]
test-coverage:
    @./gradlew jacocoTestReport jacocoTestCoverageVerification

# fuzz the JSON readers locally (see contributing.md), e.g. `just fuzz RequestFuzzTest` or `just fuzz RequestFuzzTest 1m`
[group("development")]
fuzz test duration='10m':
    @JAZZER_MAX_DURATION={{duration}} ./gradlew :jackson-datatype-nostr:integrationTest -Pfuzz --tests "*.{{test}}" --rerun

# run JMH benchmarks (takes several minutes)
[group("development")]
benchmark:
    @./gradlew jmh

# build javadocs
[group("development")]
javadoc:
    @./gradlew javadoc

# update metadata for dependency verification
[group("development")]
update-verification:
   @./gradlew \
     -Dorg.gradle.caching=false \
     -Dorg.gradle.configureondemand=false \
     -Dorg.gradle.parallel=false \
     dependencies dependencyTree \
     --write-verification-metadata pgp,sha256 --export-keys --write-locks

# update dependency lockfiles
[group("development")]
update-lockfiles:
    @./gradlew \
     -Dorg.gradle.caching=false \
     -Dorg.gradle.configureondemand=false \
     -Dorg.gradle.parallel=false \
     dependencies dependencyTree \
     --write-locks

# check style
[group("development")]
checkstyle:
    @./gradlew checkstyleMain checkstyleTest checkstyleIntegTest checkstyleE2eTest

# spot bugs
[group("development")]
spotbugs:
    @./gradlew -PspotbugsAllSourceSets spotbugsMain spotbugsTest spotbugsIntegTest spotbugsE2eTest

# lint files
[group("development")]
lint:
    @./gradlew autoLintGradle --no-parallel

# deploy a snapshot to maven central from this machine (see deploy.md), e.g. `just deploy-snapshot 0.6.0-SNAPSHOT`
[group("release")]
deploy-snapshot version: (_require-snapshot-version version)
    @./gradlew --no-parallel --no-configuration-cache -Prelease.version={{version}} clean assemble publishNebulaPublicationToStagingDeployRepository jreleaserDeploy

# deploy a snapshot of a pushed branch (default: current branch) via github actions (see deploy.md), e.g. `just deploy-snapshot-github 0.6.0-SNAPSHOT`
[group("release")]
deploy-snapshot-github version branch='': (_require-snapshot-version version)
    #!/usr/bin/env bash
    set -euo pipefail
    branch="{{branch}}"
    branch="${branch:-$(git rev-parse --abbrev-ref HEAD)}"
    if [ "$branch" = "HEAD" ]; then
        echo "error: detached HEAD - pass the branch explicitly, e.g. 'just deploy-snapshot-github {{version}} master'" >&2
        exit 1
    fi
    echo "Deploying '{{version}}' from branch '$branch' (as pushed to github) - approve the deployment in the workflow run."
    gh workflow run deploy.yml --ref "$branch" -f version="{{version}}"

# verify a deployment without uploading anything, e.g. `just deploy-dry-run 0.6.0 -Psigning.password="$SIGNING_PASSWORD"`
# (artifacts are only signed if signing is configured, see publish.gradle)
[group("release")]
[positional-arguments]
deploy-dry-run version *args:
    #!/usr/bin/env bash
    set -euo pipefail
    shift # the remaining arguments are passed to gradle as given (quoting preserved)
    ./gradlew --no-parallel --no-configuration-cache -Prelease.version="{{version}}" "$@" clean assemble sign publishNebulaPublicationToStagingDeployRepository jreleaserDeploy --dryrun

# install all modules into the local maven repository (~/.m2), e.g. `just install 0.6.0-SNAPSHOT`
[group("release")]
install version: (_require-snapshot-version version)
    @./gradlew --no-configuration-cache -Prelease.version={{version}} publishNebulaPublicationToMavenLocal

# same versions as accepted by the deploy workflow (.github/workflows/deploy.yml)
_require-snapshot-version version:
    #!/usr/bin/env bash
    [[ "{{version}}" =~ ^[0-9]+\.[0-9]+\.[0-9]+-SNAPSHOT$ ]] || { echo "error: not a snapshot version: '{{version}}' (expected e.g. '0.6.0-SNAPSHOT')" >&2; exit 1; }
