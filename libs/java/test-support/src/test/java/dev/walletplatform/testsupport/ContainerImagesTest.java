package dev.walletplatform.testsupport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.testcontainers.utility.DockerImageName;
import org.testcontainers.utility.ImageNameSubstitutor;
import org.testcontainers.utility.TestcontainersConfiguration;

class ContainerImagesTest {

  @Test
  void containerImagesReadVersionsFile() throws IOException {
    var versions = new Properties();
    try (var file = Files.newBufferedReader(RepositoryFiles.path("deploy/versions.env"))) {
      versions.load(file);
    }

    assertThat(ContainerImages.get("POSTGRES_IMAGE"))
        .contains("@sha256:")
        .isEqualTo(versions.getProperty("POSTGRES_IMAGE"));
    assertThatThrownBy(() -> ContainerImages.get("NO_SUCH_IMAGE"))
        .hasMessageContaining("deploy/versions.env")
        .hasMessageContaining("NO_SUCH_IMAGE");
  }

  @Test
  void cleanupContainerRunsThePinnedImage() {
    // The lookup that Testcontainers itself uses, so a lost registration is found too.
    var substitutor = ImageNameSubstitutor.instance();
    var requested =
        DockerImageName.parse(TestcontainersConfiguration.getInstance().getRyukImage())
            .withTag("some-version");
    var other = DockerImageName.parse(ContainerImages.get("POSTGRES_IMAGE"));

    assertThat(substitutor.apply(requested).asCanonicalNameString())
        .isEqualTo(ContainerImages.get("RYUK_IMAGE"));
    assertThat(substitutor.apply(other)).isEqualTo(other);
  }

  @Test
  void unknownRepositoryFileIsNamed() {
    assertThatThrownBy(() -> RepositoryFiles.path("deploy/no-such-file"))
        .hasMessageContaining("deploy/no-such-file");
  }
}
