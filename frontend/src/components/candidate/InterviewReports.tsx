import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import clsx from 'clsx';
import { ChevronDown, FileText, Trash2 } from 'lucide-react';
import { api } from '../../lib/api';
import { useAuth } from '../../lib/auth';
import { useToast } from '../../lib/toast';
import { fmtDateTime } from '../../lib/format';
import type { InterviewReport } from '../../lib/types';
import { Spinner } from '../ui/States';

/**
 * The interview reports saved from the Q&A: each one is a short card (when, which round and post, who, how many
 * questions were answered, the summary). Click a report to open the questions and answers.
 */
export function InterviewReports({ candidateId }: { candidateId: number }) {
  const toast = useToast();
  const queryClient = useQueryClient();
  const { user, isAdmin } = useAuth();
  const [openId, setOpenId] = useState<number | null>(null);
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

  const reports = list.data ?? [];
  return (
    <section id="interview-reports" className="panel scroll-mt-6 p-5">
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
          <p className="mt-1.5 text-xs text-ink-3">No reports yet. Answer the questions above and press Save report.</p>
        </div>
      )}

      <ul className="space-y-2.5">
        {reports.map((r) => {
          const isOpen = openId === r.id;
          const canDelete = isAdmin || r.author === user?.username;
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
                  <span className="block text-sm font-semibold text-ink">{heading}</span>
                  <span className="mt-0.5 block text-[11px] text-ink-3">
                    {r.interviewLabel ? `${r.interviewLabel} · ` : ''}
                    <span className="font-medium text-ink-2">{r.author}</span> · {fmtDateTime(r.createdAt)} · {r.answered} of {r.totalQuestions} answered
                  </span>
                  {r.summary && (
                    <span className={clsx('mt-1.5 block whitespace-pre-wrap break-words rounded-lg bg-raised px-2.5 py-1.5 text-xs text-ink-2', !isOpen && 'line-clamp-2')}>
                      <strong className="text-ink">Summary:</strong> {r.summary}
                    </span>
                  )}
                  {!r.summary && !isOpen && <span className="mt-1 block text-[11px] text-ink-3">Click to see the questions and answers.</span>}
                </span>
                <ChevronDown size={15} className={clsx('mt-1 shrink-0 text-ink-3 transition', isOpen && 'rotate-180')} />
              </button>
              {isOpen && (
                <div className="border-t border-line/50 px-3 pb-3 pt-2.5">
                  {r.entries.length === 0 ? (
                    <p className="text-xs text-ink-3">No questions were answered in this report.</p>
                  ) : (
                    <ol className="space-y-3">
                      {r.entries.map((e, n) => (
                        <li key={n} className="text-sm">
                          <p className="font-medium text-ink"><span className="text-ink-3">{n + 1}.</span> {e.question}</p>
                          {e.questionTa && <p className="ml-4 text-xs text-ink-3">{e.questionTa}</p>}
                          <p className="ml-4 mt-1 whitespace-pre-wrap break-words text-ink-2">{e.answer}</p>
                        </li>
                      ))}
                    </ol>
                  )}
                  {canDelete && (
                    <div className="mt-3 flex justify-end">
                      <button
                        type="button"
                        className="btn-ghost px-2 py-1 text-xs hover:text-bad"
                        disabled={remove.isPending}
                        onClick={() => window.confirm('Delete this report? This cannot be undone.') && remove.mutate(r.id)}
                      >
                        <Trash2 size={13} /> Delete report
                      </button>
                    </div>
                  )}
                </div>
              )}
            </li>
          );
        })}
      </ul>
    </section>
  );
}
