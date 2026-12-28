import { type Counter, metrics } from '@opentelemetry/api';
import { SKIP_REASONS, type SkipReason } from './malformed-message.error.js';

/**
 * Counts the messages that were skipped because they are malformed. Without a registered SDK the calls do nothing.
 * The meter comes from the provider that is registered when this object is made, so the SDK has to be there first.
 */
export class SkippedEventsCounter {
  private readonly counter: Counter;

  constructor(private readonly topic: string) {
    this.counter = metrics.getMeter('notification').createCounter('notification.events.skipped', {
      description: 'Messages skipped because they cannot be decoded or have invalid content',
    });
    // A series exists from its first value on. An alert on its increase needs it before the first bad message.
    for (const reason of SKIP_REASONS) this.counter.add(0, { topic, reason });
  }

  increment(reason: SkipReason): void {
    this.counter.add(1, { topic: this.topic, reason });
  }
}
