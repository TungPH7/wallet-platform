import { fileURLToPath } from 'node:url';
import { Pact, SpecificationVersion } from '@pact-foundation/pact';
import { expect, test } from 'vitest';
import { readTransfer } from '../src/transfer-handler';

const PROTO_FILE = fileURLToPath(new URL('../../proto/spike/v1/transfer_sample.proto', import.meta.url));
const PACT_DIR = fileURLToPath(new URL('../../pacts', import.meta.url));
const PLUGIN_VERSION = '0.8.1';
// Without the plugin on disk, Pact downloads it inside this test; vitest's default is 5 seconds.
const FIRST_RUN_TIMEOUT_MS = 120_000;

const SAMPLE = { transferId: '5f0c7c1e-0000-4000-8000-000000000001', amount: 150000n };

test(
  'the consumer reads a transfer sample and writes the contract',
  async () => {
    const pact = new Pact({
      consumer: 'spike-notification',
      provider: 'spike-wallet-ledger',
      spec: SpecificationVersion.SPECIFICATION_VERSION_V4,
      dir: PACT_DIR,
      logLevel: 'warn',
    });

    // Format of the expected message: "The Protobuf test configuration" in the plugin's README and
    // docs/matching-rule-definition-expressions.md in pact-foundation/pact-plugins.
    const expected = {
      'pact:proto': PROTO_FILE,
      'pact:message-type': 'TransferSample',
      'pact:content-type': 'application/protobuf',
      transfer_id: `notEmpty('${SAMPLE.transferId}')`,
      amount: `matching(regex, '[1-9][0-9]*', '${SAMPLE.amount}')`,
    };

    await pact
      .addAsynchronousInteraction()
      .usingPlugin({ plugin: 'protobuf', version: PLUGIN_VERSION })
      .expectsToReceive('a completed transfer sample')
      .withPluginContents(JSON.stringify(expected), 'application/protobuf')
      .executeTest(async (message) => {
        const received = readTransfer(Buffer.from(String(message.contents.content), 'base64'));
        expect(received).toEqual(SAMPLE);
      });
  },
  FIRST_RUN_TIMEOUT_MS,
);
