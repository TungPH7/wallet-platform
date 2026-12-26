package dev.walletplatform.testsupport;

import java.nio.file.Files;
import java.nio.file.Path;

/** Finds files of the repository, whatever module directory the test runs in. */
public final class RepositoryFiles {

  private RepositoryFiles() {}

  /** Absolute path of a file or directory given relative to the root of the repository. */
  public static Path path(String relative) {
    var start = Path.of("").toAbsolutePath();
    for (var directory = start; directory != null; directory = directory.getParent()) {
      // The root of the repository is the only directory with this file.
      if (Files.exists(directory.resolve("pnpm-workspace.yaml"))) {
        var file = directory.resolve(relative).normalize();
        if (Files.notExists(file)) {
          throw new IllegalArgumentException("The repository has no " + relative);
        }
        return file;
      }
    }
    throw new IllegalStateException("No repository around the working directory " + start);
  }
}
