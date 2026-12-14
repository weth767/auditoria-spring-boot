# Publishing to Maven Central

The `central` Maven profile builds source and Javadoc JARs, signs artifacts with GPG and uploads a deployment to the Sonatype Central Publisher Portal. Final publication is manual. A GitHub release does not publish the artifact to Central.

1. Sign in to the [Central Publisher Portal](https://central.sonatype.com/) with the intended account and verify the `io.github.weth767` namespace. Create a Sonatype user token; it is separate from GitHub credentials.
2. Add a `central` server to `%USERPROFILE%\.m2\settings.xml` on Windows or `~/.m2/settings.xml` on Linux/macOS, and keep credentials in environment variables or a CI secret store:

```xml
<settings xmlns="http://maven.apache.org/SETTINGS/1.2.0">
  <servers>
    <server>
      <id>central</id>
      <username>${env.CENTRAL_USERNAME}</username>
      <password>${env.CENTRAL_PASSWORD}</password>
    </server>
  </servers>
</settings>
```

3. Install GnuPG, generate a signing key, protect the private key and passphrase, and publish only the public key to a keyserver. Verify its fingerprint and availability. Select a non-default key with `-Dgpg.keyname=FINGERPRINT` if needed.
4. Review license, metadata, code and version in `pom.xml`. Published Central versions are immutable. Do not reuse a version that has already been published; this English API and schema are breaking changes.
5. With Java 17 and GPG available, run `.\mvnw.cmd --batch-mode --no-transfer-progress -Pcentral clean deploy` (use `./mvnw` on Linux/macOS). The command runs tests, signs and uploads; uploading alone does not publish.
6. In the portal, inspect the deployment, wait for validation and choose **Publish**. Investigate validation failures and upload again after correction. Allow time for propagation and verify consumption without a locally cached artifact.

Consumers can then use the Maven coordinates shown in the [README](README.md). Update the version for each release. GitHub release tags are independent of Central deployment.

References: [Central Maven plugin](https://central.sonatype.org/publish/publish-portal-maven/), [GPG requirements](https://central.sonatype.org/publish/requirements/gpg/), and [namespace setup](https://central.sonatype.org/register/namespace/).
