import { notFound } from 'next/navigation';

/** Every address without a page of its own, so that the not-found page has the frame and the language. */
export default function UnknownPage(): never {
  notFound();
}
