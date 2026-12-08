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
    # `--rerun` only applies to the last task selector, so force re-execution of the whole (small) graph
    @./gradlew test integrationTest e2eTest --rerun-tasks

# run unit tests, generate jacoco coverage report and verify minimum coverage
[group("development")]
test-coverage:
    @./gradlew jacocoTestReport jacocoTestCoverageVerification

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
deploy-snapshot version:
    @case "{{version}}" in *-SNAPSHOT) ;; *) echo "error: version must end with '-SNAPSHOT', e.g. '0.6.0-SNAPSHOT'" >&2; exit 1;; esac
    @./gradlew --no-parallel -Prelease.version={{version}} clean assemble publishNebulaPublicationToStagingDeployRepository jreleaserDeploy

# install all modules into the local maven repository (~/.m2), e.g. `just install 0.6.0-SNAPSHOT`
[group("release")]
install version:
    @case "{{version}}" in *-SNAPSHOT) ;; *) echo "error: version must end with '-SNAPSHOT', e.g. '0.6.0-SNAPSHOT'" >&2; exit 1;; esac
    @./gradlew -Prelease.version={{version}} publishNebulaPublicationToMavenLocal

# verify a deployment without uploading anything, e.g. `just deploy-dry-run 0.6.0`
[group("release")]
deploy-dry-run version:
    @./gradlew --no-parallel -Prelease.version={{version}} clean assemble publishNebulaPublicationToStagingDeployRepository jreleaserDeploy --dryrun
