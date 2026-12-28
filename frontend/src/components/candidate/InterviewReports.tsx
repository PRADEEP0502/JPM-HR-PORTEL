import { useRef, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import clsx from 'clsx';
import { Check, ChevronDown, Download, FileText, Maximize2, Pencil, Trash2 } from 'lucide-react';
import { api } from '../../lib/api';
import { useAuth } from '../../lib/auth';
import { useToast } from '../../lib/toast';
import { fmtDateTime } from '../../lib/format';
import type { InterviewReport } from '../../lib/types';
import { Spinner } from '../ui/States';
import { Modal } from '../ui/Modal';
import { ReportSheet, SHEET_CSS, printSheet, type SheetCandidate } from './ReportSheet';

/**
 * The interview reports saved from the Q&A: each one is a short card (when, which round and post, who, how many
 * questions were answered, the summary). Click a report to open the questions and answers. Its author or an
 * administrator can correct the answers and the summary.
 */
export function InterviewReports({ candidateId, candidate }: { candidateId: number; candidate?: SheetCandidate }) {
  const toast = useToast();
  const queryClient = useQueryClient();
  const { user, isAdmin } = useAuth();
  const [openId, setOpenId] = useState<number | null>(null);
  const sheetRef = useRef<HTMLElement>(null);
  const fullRef = useRef<HTMLElement>(null);
  const [fullId, setFullId] = useState<number | null>(null);
  const pdfTitle = (r: InterviewReport) => `Interview report – ${candidate?.name ?? 'Candidate'}${r.round ? ` – ${r.round}` : ''}`;
  const downloadPdf = (sheet: HTMLElement | null, r: InterviewReport) => {
    if (!sheet || !printSheet(sheet, pdfTitle(r))) toast('error', 'The browser blocked the new window. Allow pop-ups for this site and try again.');
  };
  const key = ['interview-reports', candidateId];
  const list = useQuery({ queryKey: key, queryFn: () => api.get<InterviewReport[]>(`/candidates/${candidateId}/interview-reports`) });

  const remove = useMutation({
    mutationFn: (id: number) => api.del(`/candidates/${candidateId}/interview-reports/${id}`),
    onSuccess: () => {
      toast('success', 'Report deleted');
      void queryClient.invalidateQueries({ queryKey: key });
    },
    onError: (e) => toast('error', e.message),
  });

  const [draft, setDraft] = useState<{ id: number; summary: string; answers: string[] } | null>(null);
  const edit = useMutation({
    mutationFn: (d: { id: number; summary: string; answers: string[] }) =>
      api.put(`/candidates/${candidateId}/interview-reports/${d.id}`, { summary: d.summary, answers: d.answers }),
    onSuccess: () => {
      toast('success', 'Report updated');
      setDraft(null);
      void queryClient.invalidateQueries({ queryKey: key });
    },
    onError: (e) => toast('error', e.message),
  });

  const reports = list.data ?? [];
  return (
    <section id="interview-reports" className="panel scroll-mt-6 p-5">
      <style>{SHEET_CSS}</style>
      <div className="mb-3 flex items-center justify-between gap-2">
        <h2 className="flex items-center gap-2 text-[15px] font-semibold">
          <FileText size={16} className="text-ink-3" /> Interview reports
        </h2>
        <span className="text-[11px] text-ink-3">HR team only</span>
      </div>

      {list.isLoading && <div className="flex justify-center py-4"><Spinner /></div>}
      {list.isError && <p className="text-sm text-bad">Could not load the reports.</p>}
      {list.data && reports.length === 0 && (
        <div className="rounded-xl border border-dashed border-line/70 p-6 text-center">
          <FileText size={20} className="mx-auto text-ink-3" />
          <p className="mt-1.5 text-xs text-ink-3">No reports yet. Ask the questions above with the microphone on, then press Save report.</p>
        </div>
      )}

      <ul className="space-y-2.5">
        {reports.map((r) => {
          const isOpen = openId === r.id;
          const editing = draft?.id === r.id ? draft : null;
          const canChange = isAdmin || r.author === user?.username;
          const heading = [r.round, r.post ? `${r.post} post` : null].filter(Boolean).join(' · ') || 'Interview report';
          return (
            <li key={r.id} className="rounded-xl border border-line/60 bg-card">
              <button
                type="button"
                className="flex w-full items-start gap-3 px-3 py-2.5 text-left"
                aria-expanded={isOpen}
                onClick={() => setOpenId(isOpen ? null : r.id)}
              >
                <span className="min-w-0 flex-1">
                  <span className="block text-[13px] font-semibold uppercase tracking-[0.06em] text-ink">{heading}</span>
                  <span className="mt-0.5 block text-[11px] text-ink-3">
                    {r.interviewLabel ? `${r.interviewLabel} · ` : ''}
                    <span className="font-medium text-ink-2">{r.author}</span> · {fmtDateTime(r.createdAt)} · {r.answered} of {r.totalQuestions} answered
                  </span>
                  {r.summary && !isOpen && (
                    <span className="mt-1.5 line-clamp-2 block whitespace-pre-wrap break-words rounded-lg bg-raised px-2.5 py-1.5 text-xs text-ink-2">
                      <strong className="text-[10px] uppercase tracking-[0.08em] text-ink">Summary</strong> {r.summary}
                    </span>
                  )}
                  {!r.summary && !isOpen && <span className="mt-1 block text-[11px] text-ink-3">Click to see the questions and answers.</span>}
                </span>
                <ChevronDown size={15} className={clsx('mt-1 shrink-0 text-ink-3 transition', isOpen && 'rotate-180')} />
              </button>
              {isOpen && (
                <div className="border-t border-line/50 px-3 pb-3 pt-3">
                  {!editing && <ReportSheet ref={sheetRef} report={r} candidate={candidate} />}
                  {editing && (r.entries.length === 0 ? (
                    <p className="text-xs text-ink-3">No questions were answered in this report.</p>
                  ) : (
                    <ol className="space-y-3">
                      {r.entries.map((e, n) => (
                        <li key={n} className="text-sm">
                          {/* question in blue, answer in green */}
                          <p className="font-semibold text-[#8fb4ff]">{n + 1}. {e.question}</p>
                          {e.questionTa && <p className="ml-4 text-xs text-[#8fb4ff]/80">{e.questionTa}</p>}
                          {editing ? (
                            <textarea
                              className="input mt-1.5 min-h-[64px] text-sm text-[#7fdca6]"
                              maxLength={1500}
                              disabled={edit.isPending}
                              aria-label={`Answer ${n + 1}`}
                              value={editing.answers[n] ?? ''}
                              onChange={(ev) => setDraft({ ...editing, answers: editing.answers.map((a, i) => (i === n ? ev.target.value : a)) })}
                            />
                          ) : (
                            <p className="ml-4 mt-1.5 whitespace-pre-wrap break-words border-l-2 border-good pl-2.5 text-[#7fdca6]">
                              <span className="font-semibold">Answer:</span> {e.answer}
                            </p>
                          )}
                        </li>
                      ))}
                    </ol>
                  ))}
                  {editing && (
                    <div className="mt-3">
                      <label className="block">
                        <span className="label">Summary</span>
                        <textarea
                          className="input min-h-[64px] text-sm"
                          maxLength={2000}
                          disabled={edit.isPending}
                          value={editing.summary}
                          onChange={(ev) => setDraft({ ...editing, summary: ev.target.value })}
                        />
                      </label>
                      <p className="mt-2 text-[11px] text-ink-3">If you empty an answer, its question is taken out of the report.</p>
                      <div className="mt-2 flex justify-end gap-2">
                        <button type="button" className="btn-ghost px-2 py-1 text-xs" disabled={edit.isPending} onClick={() => setDraft(null)}>Cancel</button>
                        <button
                          type="button"
                          className="btn-primary px-2.5 py-1 text-xs"
                          disabled={edit.isPending || ![editing.summary, ...editing.answers].some((t) => t.trim())}
                          onClick={() => edit.mutate(editing)}
                        >
                          {edit.isPending ? <Spinner size={13} /> : <Check size={13} />} Save changes
                        </button>
                      </div>
                    </div>
                  )}
                  {!editing && (
                    <div className="mt-3 flex flex-wrap justify-end gap-1">
                      <button
                        type="button"
                        className="btn-ghost px-2 py-1 text-xs"
                        onClick={() => setFullId(r.id)}
                      >
                        <Maximize2 size={13} /> Full view
                      </button>
                      <button
                        type="button"
                        className="btn-ghost px-2 py-1 text-xs"
                        onClick={() => downloadPdf(sheetRef.current, r)}
                      >
                        <Download size={13} /> Download PDF
                      </button>
                      {canChange && (<>
                      <button
                        type="button"
                        className="btn-ghost px-2 py-1 text-xs"
                        disabled={edit.isPending || remove.isPending}
                        onClick={() => {
                          if (draft && !window.confirm('You are editing another report. Leave those changes?')) return;
                          setDraft({ id: r.id, summary: r.summary ?? '', answers: r.entries.map((e) => e.answer) });
                        }}
                      >
                        <Pencil size={13} /> Edit report
                      </button>
                      <button
                        type="button"
                        className="btn-ghost px-2 py-1 text-xs hover:text-bad"
                        disabled={remove.isPending}
                        onClick={() => window.confirm('Delete this report? This cannot be undone.') && remove.mutate(r.id)}
                      >
                        <Trash2 size={13} /> Delete report
                      </button>
                      </>)}
                    </div>
                  )}
                </div>
              )}
            </li>
          );
        })}
      </ul>
      {(() => {
        const r = reports.find((x) => x.id === fullId);
        return (
          <Modal
            open={!!r}
            size="full"
            title="Interview report"
            description={candidate?.name}
            onClose={() => setFullId(null)}
            footer={r && (
              <>
                <button type="button" className="btn-ghost text-sm" onClick={() => setFullId(null)}>Close</button>
                <button type="button" className="btn-primary text-sm" onClick={() => downloadPdf(fullRef.current, r)}>
                  <Download size={14} /> Download PDF
                </button>
              </>
            )}
          >
            {r && (
              <div className="flex-1 rounded-xl bg-[#2a2b30] px-3 py-6 sm:px-8 sm:py-10">
                <div className="mx-auto w-full max-w-[820px]">
                  <ReportSheet ref={fullRef} report={r} candidate={candidate} />
                </div>
              </div>
            )}
          </Modal>
        );
      })()}
    </section>
  );
}
