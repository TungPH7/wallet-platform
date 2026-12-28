import 'server-only';
import { readConfig } from '../config';
import { signInCookie } from './cookies';
import type { SignInAttempt } from './identity';

/** One for each tab with an open login page. With one more, the oldest is forgotten and has to start again. */
const MOST_OPEN_ATTEMPTS = 5;

const open = (attempts: SignInAttempt[] = []): SignInAttempt[] => {
  const oldest = Date.now() - readConfig().signInTimeoutMs;
  return attempts.filter(({ startedAt }) => startedAt > oldest);
};

export async function rememberAttempt(attempt: SignInAttempt): Promise<void> {
  const cookie = await signInCookie();
  cookie.attempts = [...open(cookie.attempts), attempt].slice(-MOST_OPEN_ATTEMPTS);
  await cookie.save();
}

/**
 * The attempt that an answer belongs to. It is good for one answer; the attempts of other tabs stay. `returnTo` is
 * there without an attempt too, for the language of the failure page.
 */
export async function takeAttempt(state: string | null): Promise<{ attempt?: SignInAttempt; returnTo: string }> {
  const cookie = await signInCookie();
  const attempts = open(cookie.attempts);
  const attempt = attempts.find((candidate) => candidate.state === state);
  if (!attempt) return { returnTo: attempts.at(-1)?.returnTo ?? '/' };
  cookie.attempts = attempts.filter((candidate) => candidate !== attempt);
  if (cookie.attempts.length > 0) await cookie.save();
  else cookie.destroy();
  return { attempt, returnTo: attempt.returnTo };
}
