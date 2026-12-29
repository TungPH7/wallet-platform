import { parse } from 'yaml';
import { readRepositoryFile, settings, variableIn } from './settings';

const SAMPLE_DATA_FILE = 'deploy/tenants/sample-data.yaml';

/** A sample user, as deploy/tenants/sample-data.schema.json describes it. */
export interface SampleUser {
  readonly id: string;
  readonly username: string;
  readonly displayName: string;
  readonly walletNumber: string;
}

/** The sample user of that name; an unknown one throws. */
export function sampleUser(tenantId: string, username: string): SampleUser {
  const data = parse(readRepositoryFile(SAMPLE_DATA_FILE)) as { tenants: { tenantId: string; users: SampleUser[] }[] };
  const user = data.tenants
    .find((tenant) => tenant.tenantId === tenantId)
    ?.users.find((candidate) => candidate.username === username);
  if (!user) throw new Error(`${SAMPLE_DATA_FILE} has no user "${username}" of the tenant "${tenantId}"`);
  return user;
}

/**
 * The password of a sample user, from the file of E2E_CREDENTIALS_FILE. Give it to nothing that reports its
 * arguments: no `fill`, no assertion, no step title. To sign in, call `signIn`.
 */
export function passwordOf(tenantId: string, username: string): string {
  // The same name as sample_password_name in scripts/lib/secrets.sh.
  const name = `SAMPLE_PASSWORD_${tenantId}_${username}`.replaceAll('-', '_').toUpperCase();
  return variableIn(settings.credentialsFile, name);
}
