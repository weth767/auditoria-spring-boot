# GitHub publishing reference

The project is prepared for Maven Central; see the [current publishing guide](GUIA-PUBLICACAO-MAVEN-CENTRAL.md). The former automatic GitHub Packages publishing workflow has been removed. A GitHub release alone does not publish a Maven artifact.

To publish the source, review the files, license, metadata and version, run `.\mvnw.cmd clean verify` (or `./mvnw clean verify`), and push the reviewed commit to the intended repository with the desired visibility. Set up a remote and authentication appropriate to the account or organization. Create a GitHub release and matching tag if desired, independently of the Central deployment.

GitHub Packages remains an alternative, but requires its own publishing configuration and credentials. Maven consumers generally need authentication even for public packages. Keep credentials outside the repository; configure matching server IDs in Maven settings and the consumer repository definition. See the [GitHub Maven registry documentation](https://docs.github.com/en/packages/working-with-a-github-packages-registry/working-with-the-apache-maven-registry).
