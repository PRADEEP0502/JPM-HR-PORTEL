import { forwardRef } from 'react';
import { fmtDateTime } from '../../lib/format';
import type { InterviewReport } from '../../lib/types';

/**
 * One interview report laid out like a printed page: white paper, the system SF font, headings in capitals.
 * The same markup and the same CSS are used for the Download PDF window, so the PDF looks exactly like the screen.
 */
export const SHEET_CSS = `
.rs{--rs-ink:#111113;--rs-muted:#6e6e73;--rs-line:#e5e5ea;--rs-q:#1d4ed8;--rs-a:#15803d;
  background:#fff;color:var(--rs-ink);border-radius:6px;padding:28px 28px 32px;
  font-family:-apple-system,BlinkMacSystemFont,"SF Pro Text","SF Pro Display","Segoe UI Variable","Segoe UI",Inter,Roboto,"Helvetica Neue",Arial,"Noto Sans Tamil",sans-serif;
  font-size:13px;line-height:1.55;-webkit-font-smoothing:antialiased;box-shadow:0 1px 2px rgba(0,0,0,.25),0 8px 24px rgba(0,0,0,.18)}
.rs *{box-sizing:border-box;margin:0}
.rs h1,.rs h2,.rs h3,.rs .rs-k{text-transform:uppercase;letter-spacing:.08em}
.rs-top{display:flex;justify-content:space-between;align-items:flex-start;gap:16px;padding-bottom:14px;border-bottom:2px solid var(--rs-ink)}
.rs-brand{font-size:10px;font-weight:600;letter-spacing:.18em;text-transform:uppercase;color:var(--rs-muted)}
.rs h1{font-size:19px;font-weight:700;letter-spacing:.06em;margin-top:4px}
.rs-name{font-size:15px;font-weight:600;margin-top:6px}
.rs-code{font-size:11px;font-weight:500;color:var(--rs-muted);text-align:right;white-space:nowrap;font-variant-numeric:tabular-nums;border:1px solid var(--rs-line);border-radius:4px;padding:2px 7px}
.rs-meta{display:grid;grid-template-columns:repeat(auto-fit,minmax(130px,1fr));gap:10px 18px;padding:14px 0;border-bottom:1px solid var(--rs-line)}
.rs-k{display:block;font-size:9.5px;font-weight:600;color:var(--rs-muted)}
.rs-v{display:block;font-size:12.5px;font-weight:500;margin-top:2px;overflow-wrap:anywhere}
.rs h2{font-size:11px;font-weight:700;color:var(--rs-ink);margin:20px 0 8px}
.rs-sum{white-space:pre-wrap;overflow-wrap:anywhere;color:#3a3a3c}
.rs-qa{list-style:none;padding:0}
.rs-qa>li{padding:12px 0;border-top:1px solid var(--rs-line);break-inside:avoid}
.rs-qa>li:first-child{border-top:0;padding-top:2px}
.rs-q{display:flex;gap:10px;font-weight:600;color:var(--rs-q)}
.rs-n{flex:none;min-width:24px;font-size:11px;font-weight:700;letter-spacing:.04em;padding-top:1px}
.rs-ta{margin:3px 0 0 34px;font-size:12px;line-height:1.5;color:var(--rs-muted)}
.rs-a{margin:8px 0 0 34px;padding-left:10px;border-left:2px solid var(--rs-a);color:var(--rs-a);white-space:pre-wrap;overflow-wrap:anywhere}
.rs-a .rs-k{color:var(--rs-a);margin-bottom:2px}
.rs-empty{color:var(--rs-muted);font-size:12px}
@media (max-width:520px){.rs{padding:20px 18px 24px}.rs-ta,.rs-a{margin-left:0}.rs-q{gap:8px}.rs h1{font-size:17px}}
.rs-foot{margin-top:22px;padding-top:10px;border-top:1px solid var(--rs-line);font-size:10px;color:var(--rs-muted);display:flex;justify-content:space-between;gap:12px}
`;

export interface SheetCandidate {
  name: string;
  code?: string | null;
}

export const ReportSheet = forwardRef<HTMLElement, { report: InterviewReport; candidate?: SheetCandidate }>(function ReportSheet(
  { report: r, candidate },
  ref,
) {
  const meta: [string, string | null][] = [
    ['Round', r.round],
    ['Post', r.post],
    ['Interview', r.interviewLabel],
    ['Taken by', r.author],
    ['Saved on', fmtDateTime(r.createdAt)],
    ['Answered', `${r.answered} of ${r.totalQuestions}`],
  ];
  return (
    <article ref={ref} className="rs">
      <header className="rs-top">
        <div>
          <p className="rs-brand">JPM · HR Portal</p>
          <h1>Interview report</h1>
          {candidate && <p className="rs-name">{candidate.name}</p>}
        </div>
        {candidate?.code && <p className="rs-code">{candidate.code}</p>}
      </header>

      <dl className="rs-meta">
        {meta.filter(([, v]) => v).map(([k, v]) => (
          <div key={k}>
            <dt className="rs-k">{k}</dt>
            <dd className="rs-v">{v}</dd>
          </div>
        ))}
      </dl>

      {r.summary && (
        <>
          <h2>Summary</h2>
          <p className="rs-sum">{r.summary}</p>
        </>
      )}

      <h2>Questions and answers</h2>
      {r.entries.length === 0 ? (
        <p className="rs-empty">No questions were answered in this report.</p>
      ) : (
        <ol className="rs-qa">
          {r.entries.map((e, n) => (
            <li key={n}>
              <p className="rs-q"><span className="rs-n">Q{n + 1}</span><span>{e.question}</span></p>
              {e.questionTa && <p className="rs-ta">{e.questionTa}</p>}
              <div className="rs-a">
                <span className="rs-k">Answer</span>
                {e.answer}
              </div>
            </li>
          ))}
        </ol>
      )}

      <footer className="rs-foot">
        <span>HR team only · Confidential</span>
        <span>Report #{r.id}</span>
      </footer>
    </article>
  );
});

const escapeHtml = (s: string) => s.replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[c]!);

/**
 * Opens the sheet alone in a new window and starts printing, where "Save as PDF" gives the PDF file.
 * The window must be opened inside the click, or the browser blocks it.
 */
export function printSheet(sheet: HTMLElement, title: string): boolean {
  const win = window.open('', '_blank');
  if (!win) return false;
  win.document.write(`<!doctype html><html><head><meta charset="utf-8"><title>${escapeHtml(title)}</title>
<style>${SHEET_CSS}
@page{size:A4;margin:14mm}
html,body{background:#fff;margin:0}
body{padding:0}
.rs{box-shadow:none;border-radius:0;padding:0;max-width:760px;margin:0 auto}
@media screen{body{padding:24px}}
</style></head><body>${sheet.outerHTML}</body></html>`);
  win.document.close();
  win.focus();
  // let the fonts and layout settle before the print dialog opens
  win.setTimeout(() => win.print(), 250);
  return true;
}
