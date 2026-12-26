package dev.walletplatform.testsupport;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;

/** Container images for tests, from the one file that names them. */
public final class ContainerImages {

  private static final String VERSIONS_FILE = "deploy/versions.env";

  private ContainerImages() {}

  /** The reference {@code <name>:<tag>@<digest>} that the file gives to the variable. */
  public static String get(String name) {
    var prefix = name + "=";
    try (var lines = Files.lines(RepositoryFiles.path(VERSIONS_FILE))) {
      return lines
          .filter(line -> line.startsWith(prefix))
          .map(line -> line.substring(prefix.length()))
          .findFirst()
          .orElseThrow(
              () -> new IllegalArgumentException(VERSIONS_FILE + " has no variable " + name));
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
