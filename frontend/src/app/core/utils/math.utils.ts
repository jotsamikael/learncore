import katex from 'katex';

/** Draws the formulas of a question written in the editor. The rest of the HTML does not change. */
export function renderMath(html: string): string {
  if (!html.includes('math-tex') && !html.includes('mathtex')) {
    return html;
  }
  const doc = new DOMParser().parseFromString(html, 'text/html');
  doc.querySelectorAll('span.math-tex').forEach((span) => {
    const raw = span.textContent?.trim() ?? '';
    if (!raw) {
      return;
    }
    const displayMode = raw.startsWith('\\[') && raw.endsWith('\\]');
    const inline = raw.startsWith('\\(') && raw.endsWith('\\)');
    try {
      span.innerHTML = katex.renderToString(
        inline || displayMode ? raw.slice(2, -2).trim() : raw,
        { displayMode, throwOnError: false }
      );
    } catch {
      /* keep original text */
    }
  });
  return doc.body.innerHTML;
}
