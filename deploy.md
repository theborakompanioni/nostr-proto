
# Deployment

### Maven Central
All modules are released together as a single Maven Central deployment: each module is staged into
the shared `build/staging-deploy` directory of the root project, and `jreleaserDeploy` uploads them
as one bundle. Either all modules are published or none.

Publish all modules to Maven Central (notice params `signing.password`):
```sh
./gradlew --no-parallel \
    clean assemble \
    sign -Psigning.password=secret \
    publishNebulaPublicationToStagingDeployRepository \
    jreleaserDeploy -Prelease.version=1.0.0
```

Deployment is only active for release versions; snapshot versions are skipped.

Verify the bundle without uploading it (written to `build/jreleaser/deploy/`):
```sh
./gradlew --no-parallel \
    clean assemble \
    publishNebulaPublicationToStagingDeployRepository \
    jreleaserDeploy --dryrun -Prelease.version=1.0.0
```

In your local `~/.jreleaser/config.properties` you need
```properties
JRELEASER_MAVENCENTRAL_USERNAME=<YOUR_USERNAME>
JRELEASER_MAVENCENTRAL_TOKEN=<YOUR_TOKEN>

JRELEASER_GITHUB_TOKEN=DO_NOT_SET_REAL_TOKEN_FOR_NOW___THIS_IS_JUST_TO_MAKE_THE_BUILD_HAPPY
```

## Resources
- Maven Central Publish Guide: https://central.sonatype.org/publish/publish-portal-api/
- https://discuss.gradle.org/t/how-to-publish-artifacts-signatures-asc-files-using-maven-publish-plugin/7422/24
- JReleaser (GitHub): https://github.com/jreleaser/jreleaser
- JReleaser (Docs): https://jreleaser.org/guide/latest/examples/maven/maven-central.html
