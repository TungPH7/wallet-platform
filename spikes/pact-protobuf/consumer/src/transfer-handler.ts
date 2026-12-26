import { fromBinary } from '@bufbuild/protobuf';
import { TransferSampleSchema } from './gen/spike/v1/transfer_sample_pb';

/** What the notification side keeps from the event. */
export interface ReceivedTransfer {
  transferId: string;
  amount: bigint;
}

/** Decodes one message the way a Kafka consumer would and rejects values it cannot use. */
export function readTransfer(bytes: Uint8Array): ReceivedTransfer {
  const message = fromBinary(TransferSampleSchema, bytes);
  if (message.transferId === '') throw new Error('transfer_id is empty');
  if (message.amount <= 0n) throw new Error('amount is not greater than 0');
  return { transferId: message.transferId, amount: message.amount };
}
