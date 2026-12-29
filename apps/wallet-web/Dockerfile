# Runs what `bash scripts/slice.sh up --all` has built: .next/ by `next build`, and image/ by `pnpm deploy`, which
# holds the production dependencies in the versions of pnpm-lock.yaml.
# The base image comes from NODE_BASE_IMAGE in deploy/versions.env and has no default here.
ARG NODE_BASE_IMAGE
FROM ${NODE_BASE_IMAGE}

# Outside every home directory: the account below has none. scripts/slice.sh knows the old builds of this project by
# this path (decision 0038), so it stays the first step.
WORKDIR /opt/wallet-platform/wallet-web
COPY image/node_modules node_modules
COPY package.json next.config.mjs ./
COPY .next .next

# NO_COLOR: the log is read by programs too, and colour codes get in their way.
ENV NODE_ENV=production NO_COLOR=1 NEXT_TELEMETRY_DISABLED=1
# An account that is not root and needs no entry in the image. It can read the program and not change it.
USER 10001:10001

EXPOSE 8080
CMD ["node", "node_modules/next/dist/bin/next", "start", "--port", "8080"]
