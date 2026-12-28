import type { Locale } from '@wallet-platform/platform-support';
import type messages from './messages/vi.json';

// Lets the compiler refuse a message key that does not exist.
declare module 'next-intl' {
  interface AppConfig {
    Locale: Locale;
    Messages: typeof messages;
  }
}
