package dev.walletplatform.testsupport;

import org.testcontainers.utility.DockerImageName;
import org.testcontainers.utility.ImageNameSubstitutor;

/**
 * Makes Testcontainers run its cleanup container (Ryuk) from RYUK_IMAGE, which has a digest,
 * instead of the tag written in the library. Testcontainers finds this class through
 * META-INF/services.
 */
public final class PinnedCleanupImage extends ImageNameSubstitutor {

  private static final String CLEANUP_REPOSITORY = "testcontainers/ryuk";

  @Override
  public DockerImageName apply(DockerImageName original) {
    return original.getRepository().equals(CLEANUP_REPOSITORY)
        ? DockerImageName.parse(ContainerImages.get("RYUK_IMAGE"))
            .asCompatibleSubstituteFor(original)
        : original;
  }

  @Override
  protected String getDescription() {
    return "cleanup image from deploy/versions.env";
  }
}
