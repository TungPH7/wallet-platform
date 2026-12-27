#!/usr/bin/env bash
# Creates the Kafka topics of the platform. Brokers do not create a topic by themselves, so a client that
# misspells a name gets an error. Running it again changes nothing, also when a topic has data.
#
# Runs inside the Kafka image and uses the tools of that image only: as a one-shot container of the local
# slice (deploy/compose/infra.yaml), and in the containers of the tests.
#
# KAFKA_BOOTSTRAP_SERVERS: address of the brokers, <host>:<port>.
set -euo pipefail

: "${KAFKA_BOOTSTRAP_SERVERS:?KAFKA_BOOTSTRAP_SERVERS is not set}"

# The tool is a Java program that needs little memory.
export KAFKA_HEAP_OPTS="${KAFKA_HEAP_OPTS:--Xmx64m}"

create_topic() { # create_topic <name> <partitions>
  # Without --replication-factor the brokers use their own default. --if-not-exists leaves an existing topic
  # as it is, the number of its partitions included: changing that number sends the later messages of a key to
  # another partition, and their order is lost.
  /opt/kafka/bin/kafka-topics.sh --bootstrap-server "$KAFKA_BOOTSTRAP_SERVERS" \
    --create --if-not-exists --topic "$1" --partitions "$2"
}

create_topic wallet.transfer-completed.v1 3
