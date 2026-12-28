// The database of the notification service, and the only account that service has: read and write in this
// database, nothing elsewhere. The MongoDB image runs this file in mongosh, as root, when the data directory is empty.
//
// NOTIFICATION_DB_APP_PASSWORD: password of the account.
const password = process.env.NOTIFICATION_DB_APP_PASSWORD;
if (!password) throw new Error('NOTIFICATION_DB_APP_PASSWORD is not set');

const notification = db.getSiblingDB('notification');
notification.createUser({
  user: 'notification_app',
  pwd: password,
  roles: [{ role: 'readWrite', db: 'notification' }],
});

// For the list of one user of one tenant, newest first.
notification.notifications.createIndex({ tenantId: 1, recipientSubject: 1, createdAt: -1, _id: -1 });
