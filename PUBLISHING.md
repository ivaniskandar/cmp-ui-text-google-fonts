# Publishing to Maven Central

Publishing is configured in `library/build.gradle.kts` with [`com.vanniktech.maven.publish`](https://vanniktech.github.io/gradle-maven-publish-plugin/) targeting the Sonatype Central Portal.

## 1. Local verification

```bash
./gradlew :library:publishToMavenLocal
```

This publishes `xyz.ivaniskandar:cmp-ui-text-google-fonts:<version>` to `~/.m2/repository`.

## 2. Releasing to Maven Central

Configure your Maven Central Portal and GPG signing credentials in `~/.gradle/gradle.properties` (or via `ORG_GRADLE_PROJECT_*` environment variables in CI):

```properties
mavenCentralUsername=<central-portal-token-username>
mavenCentralPassword=<central-portal-token-password>

signingInMemoryKeyId=<8-char-key-id>
signingInMemoryKey=<ascii-armored-private-key>
signingInMemoryKeyPassword=<key-passphrase>
```

Then publish and release:

```bash
./gradlew :library:publishAndReleaseToMavenCentral --no-configuration-cache
```
