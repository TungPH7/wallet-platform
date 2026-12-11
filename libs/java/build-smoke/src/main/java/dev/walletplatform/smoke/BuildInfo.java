package dev.walletplatform.smoke;

/** Facts about the build that a test can check against the running JVM. */
public final class BuildInfo {
  private static final int REQUIRED_JAVA_FEATURE_VERSION = 25;

  private BuildInfo() {}

  /** The Java feature release the parent POM compiles for and the enforcer requires. */
  public static int requiredJavaFeatureVersion() {
    return REQUIRED_JAVA_FEATURE_VERSION;
  }
}
