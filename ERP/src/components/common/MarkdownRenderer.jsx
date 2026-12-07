import React from 'react';
import MermaidFlowchart from './MermaidFlowchart';

function renderInline(text) {
  if (!text) return null;
  const parts = String(text).split(/(\*\*[^*]+\*\*|`[^`]+`|\[[^\]]+\]\([^)]+\))/g);
  return parts.map((part, idx) => {
    if (part.startsWith('**') && part.endsWith('**')) {
      return (
        <strong key={idx} className="font-semibold text-[var(--color-text-primary)]">
          {part.slice(2, -2)}
        </strong>
      );
    }
    if (part.startsWith('`') && part.endsWith('`')) {
      return (
        <code
          key={idx}
          className="px-1.5 py-0.5 rounded bg-[var(--color-surface-2)] border border-[var(--color-border)] text-[11px] font-mono text-[var(--color-primary)]"
        >
          {part.slice(1, -1)}
        </code>
      );
    }
    const linkMatch = part.match(/^\[([^\]]+)\]\(([^)]+)\)$/);
    if (linkMatch) {
      return (
        <span key={idx} className="text-[var(--color-primary)] underline underline-offset-2 font-medium">
          {linkMatch[1]}
        </span>
      );
    }
    return <React.Fragment key={idx}>{part}</React.Fragment>;
  });
}

export default function MarkdownRenderer({ content = '' }) {
  const lines = String(content || '').replace(/\r\n/g, '\n').split('\n');
  const blocks = [];
  let i = 0;

  while (i < lines.length) {
    const line = lines[i];
    const trimmed = line.trim();

    if (!trimmed) {
      i++;
      continue;
    }

    if (trimmed.startsWith('```')) {
      const lang = trimmed.slice(3).trim().toLowerCase();
      const codeLines = [];
      i++;
      while (i < lines.length && !lines[i].trim().startsWith('```')) {
        codeLines.push(lines[i]);
        i++;
      }
      i++;
      const blockContent = codeLines.join('\n');
      if (lang === 'mermaid') {
        blocks.push(<MermaidFlowchart key={`mermaid-${i}`} code={blockContent} />);
      } else {
        blocks.push(
          <pre
            key={`code-${i}`}
            className="p-3.5 rounded-xl bg-[var(--color-surface-2)] border border-[var(--color-border)] overflow-x-auto text-xs font-mono text-[var(--color-text-primary)] my-3"
          >
            <code>{blockContent}</code>
          </pre>
        );
      }
      continue;
    }

    if (trimmed === '---' || trimmed === '***') {
      blocks.push(<hr key={`hr-${i}`} className="my-4 border-[var(--color-border)]" />);
      i++;
      continue;
    }

    const headingMatch = trimmed.match(/^(#{1,4})\s+(.+)$/);
    if (headingMatch) {
      const level = headingMatch[1].length;
      const text = headingMatch[2];
      const cls =
        level === 1
          ? 'text-xl font-bold text-[var(--color-text-primary)] mt-1 mb-3 pb-2 border-b border-[var(--color-border)]'
          : level === 2
            ? 'text-base font-bold text-[var(--color-text-primary)] mt-5 mb-2'
            : 'text-sm font-semibold text-[var(--color-text-primary)] mt-4 mb-1.5';
      blocks.push(
        <div key={`h-${i}`} className={cls}>
          {renderInline(text)}
        </div>
      );
      i++;
      continue;
    }

    // Markdown table
    if (trimmed.startsWith('|') && i + 1 < lines.length && lines[i + 1].trim().startsWith('|') && lines[i + 1].includes('-')) {
      const parseRow = (rowLine) =>
        rowLine
          .trim()
          .replace(/^\|/, '')
          .replace(/\|$/, '')
          .split('|')
          .map((c) => c.trim());

      const headers = parseRow(lines[i]);
      i += 2; // skip header & separator
      const rows = [];
      while (i < lines.length && lines[i].trim().startsWith('|')) {
        rows.push(parseRow(lines[i]));
        i++;
      }
      blocks.push(
        <div key={`tbl-${i}`} className="my-3 overflow-x-auto rounded-xl border border-[var(--color-border)]">
          <table className="w-full text-left border-collapse text-xs">
            <thead className="bg-[var(--color-surface-2)] border-b border-[var(--color-border)]">
              <tr>
                {headers.map((h, hIdx) => (
                  <th key={hIdx} className="px-3 py-2 font-semibold text-[var(--color-text-primary)]">
                    {renderInline(h)}
                  </th>
                ))}
              </tr>
            </thead>
            <tbody className="divide-y divide-[var(--color-border)] bg-[var(--color-surface)]">
              {rows.map((r, rIdx) => (
                <tr key={rIdx} className="hover:bg-[var(--color-surface-2)]/60">
                  {r.map((cell, cIdx) => (
                    <td key={cIdx} className="px-3 py-2 text-[var(--color-text-secondary)] align-top">
                      {renderInline(cell)}
                    </td>
                  ))}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      );
      continue;
    }

    // Unordered or ordered list
    if (/^([-*+]|\d+\.)\s+/.test(trimmed)) {
      const isOrdered = /^\d+\.\s+/.test(trimmed);
      const items = [];
      while (i < lines.length && /^([-*+]|\d+\.)\s+/.test(lines[i].trim())) {
        items.push(lines[i].trim().replace(/^([-*+]|\d+\.)\s+/, ''));
        i++;
      }
      const ListTag = isOrdered ? 'ol' : 'ul';
      blocks.push(
        <ListTag
          key={`list-${i}`}
          className={`my-2.5 pl-5 space-y-1.5 text-xs leading-relaxed text-[var(--color-text-secondary)] ${
            isOrdered ? 'list-decimal' : 'list-disc'
          }`}
        >
          {items.map((item, idx) => (
            <li key={idx}>{renderInline(item)}</li>
          ))}
        </ListTag>
      );
      continue;
    }

    // Paragraph
    blocks.push(
      <p key={`p-${i}`} className="text-xs leading-relaxed text-[var(--color-text-secondary)] my-2">
        {renderInline(trimmed)}
      </p>
    );
    i++;
  }

  return <div className="space-y-1">{blocks}</div>;
}
