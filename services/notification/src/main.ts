import 'reflect-metadata';
import { startApplication } from './application.js';
import { readConfig } from './config/notification-config.js';

const config = readConfig(process.env);

const app = await startApplication(config, {
  // Exit code 1 makes the platform start the process again. Leaving the group first lets the next process have the
  // partitions at once; the timer ends a process that cannot leave.
  onGiveUp: () => {
    setTimeout(() => process.exit(1), config.shutdownTimeoutMs);
    void app.close().finally(() => process.exit(1));
  },
});
