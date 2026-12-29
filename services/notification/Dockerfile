# Runs what `bash scripts/slice.sh up --all` has built: dist/ by the TypeScript compiler, and image/ by
# `pnpm deploy`, which holds the production dependencies in the versions of pnpm-lock.yaml.
# The base image comes from NODE_BASE_IMAGE in deploy/versions.env and has no default here.
ARG NODE_BASE_IMAGE
FROM ${NODE_BASE_IMAGE}

# Outside every home directory: the account below has none. scripts/slice.sh knows the old builds of this project by
# this path (decision 0038), so it stays the first step.
WORKDIR /opt/wallet-platform/notification
COPY image/node_modules node_modules
# The Kafka client is a native module, and the machine that built image/ can run another system. This downloads the
# binary for this one from the release of the client (decision 0033). The build fails when there is none.
RUN cd node_modules/@confluentinc/kafka-javascript \
  && node ../../@mapbox/node-pre-gyp/bin/node-pre-gyp install \
  && node -e "require('.')"
COPY package.json ./
COPY dist dist

# NO_COLOR: the log is read by programs too, and colour codes get in their way.
ENV NODE_ENV=production NO_COLOR=1
# An account that is not root and needs no entry in the image. It can read the program and not change it.
USER 10001:10001

EXPOSE 8080
CMD ["node", "--enable-source-maps", "dist/main.js"]
