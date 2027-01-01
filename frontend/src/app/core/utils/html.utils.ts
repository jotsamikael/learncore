/** Text of a rich-text value, shortened for lists. */
export function htmlToText(html?: string | null, maxLength = 120): string {
  if (!html) {
    return '—';
  }
  const text =
    new DOMParser().parseFromString(html, 'text/html').body.textContent?.trim() || '—';
  return text.length > maxLength ? `${text.slice(0, maxLength - 1)}…` : text;
}
