# Runs the jar that Maven has built (`bash scripts/slice.sh up --all` does both).
# The base image comes from JAVA_BASE_IMAGE in deploy/versions.env and has no default here.
ARG JAVA_BASE_IMAGE
FROM ${JAVA_BASE_IMAGE}

# Outside every home directory: the account below has none. scripts/slice.sh knows the old builds of this project by
# this path (decision 0038), so it stays the first step.
WORKDIR /opt/wallet-platform/wallet-ledger
COPY target/wallet-ledger-*.jar app.jar

# An account that is not root and needs no entry in the image. It can read the jar and not change it.
USER 10001:10001

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
