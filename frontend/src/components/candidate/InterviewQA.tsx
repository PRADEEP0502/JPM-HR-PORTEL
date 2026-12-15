import { useEffect, useMemo, useRef, useState } from 'react';
import { useMutation, useQuery } from '@tanstack/react-query';
import clsx from 'clsx';
import { Check, ClipboardList, ChevronRight } from 'lucide-react';
import { api } from '../../lib/api';
import { useToast } from '../../lib/toast';
import type { Interview, QuestionGuide } from '../../lib/types';
import { fmtDateTime } from '../../lib/format';
import { Spinner } from '../ui/States';
import { DictationButton } from '../ui/DictationButton';
import { appendDictation } from '../../lib/dictation';

const MAX_ANSWER = 700;
const MAX_NOTE = 2000;

type Item = { key: string; section: string; question: string };

const roundOf = (i: Interview | undefined) => /(?<![A-Za-z])(HR|AO|MD)(?![A-Za-z])/i.exec(i?.roundName ?? '')?.[1]?.toUpperCase();

/** The interview to start on: the next one still to happen, else the most recent one. */
export function defaultInterview(interviews: Interview[]): Interview | undefined {
  const open = interviews.filter((i) => i.status === 'SCHEDULED' || i.status === 'RESCHEDULED');
  const at = (i: Interview) => +new Date(i.scheduledAt);
  if (open.length) return [...open].sort((a, b) => at(a) - at(b))[0];
  return [...interviews].sort((a, b) => at(b) - at(a))[0];
}

/** The round (HR, AO or MD) of an interview; "HR" when the interview has no round set. */
export const roundKey = (i: Interview | undefined | null) => roundOf(i ?? undefined) ?? 'HR';

/** The Q&A as note text: only the questions that were answered. Split into parts that fit the note limit. */
export function buildNotes(title: string, items: Item[], answers: Record<string, string>): string[] {
  const blocks = items
    .filter((i) => (answers[i.key] ?? '').trim())
    .map((i, n) => `Q${n + 1}. ${i.question}\nA: ${answers[i.key].trim()}`);
  const parts: string[] = [];
  let cur = '';
  for (const b of blocks) {
    const head = parts.length === 0 && !cur ? `${title}\n\n` : '';
    if (cur && (cur + '\n\n' + b).length > MAX_NOTE - 40) {
      parts.push(cur);
      cur = '';
    }
    cur = cur ? `${cur}\n\n${b}` : `${head}${b}`;
  }
  if (cur) parts.push(cur);
  return parts.length > 1 ? parts.map((p, i) => `${p}\n(Part ${i + 1} of ${parts.length})`) : parts;
}

/**
 * Interview Q&A on the candidate's profile: the questions for the round and for the post, and one microphone. Pick a
 * question, switch the microphone on and speak: the words are typed under that question. Move to the next question
 * and keep talking. Saving puts every answered question into the notes as an Interview note.
 */
export function InterviewQA({ candidateId, position, interviews, focus, onSaved }: {
  candidateId: number;
  position: string | null;
  interviews: Interview[];
  /** Set when an interview's "Questions" button is pressed: the panel switches to that interview. */
  focus?: { id: number; n: number } | null;
  onSaved: () => void;
}) {
  const toast = useToast();
  const guide = useQuery({ queryKey: ['question-guide'], queryFn: () => api.get<QuestionGuide>('/interviews/question-guide'), staleTime: 3_600_000 });
  const [interviewId, setInterviewId] = useState<number | null>(() => defaultInterview(interviews)?.id ?? null);
  const chosen = interviews.find((i) => i.id === interviewId);
  const [round, setRound] = useState(() => roundKey(defaultInterview(interviews)));
  const [answers, setAnswers] = useState<Record<string, string>>({});
  const [active, setActive] = useState<string | null>(null);
  const [stopToken, setStopToken] = useState(0);
  const activeRef = useRef<string | null>(null);
  activeRef.current = active;

  const pick = (id: number | null) => {
    setInterviewId(id);
    const iv = interviews.find((i) => i.id === id);
    if (iv) setRound(roundKey(iv));
    setActive(null);
  };
  useEffect(() => {
    if (focus) pick(focus.id);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [focus?.n]);

  const roundGuide = guide.data?.rounds.find((r) => r.key === round);
  const postGuide = guide.data?.posts.find((p) => position && p.post.toLowerCase() === position.trim().toLowerCase());
  const items: Item[] = useMemo(() => [
    ...(roundGuide ? roundGuide.questions.map((q, i) => ({ key: `r${round}-${i}`, section: `${roundGuide.key} round`, question: q })) : []),
    ...(postGuide ? postGuide.questions.map((q, i) => ({ key: `p-${i}`, section: `${postGuide.post} post`, question: q })) : []),
  ], [roundGuide, postGuide, round]);

  const answered = items.filter((i) => (answers[i.key] ?? '').trim()).length;
  const title = `Interview Q&A - ${roundGuide ? roundGuide.title : 'questions'}${postGuide ? `, ${postGuide.post} post` : ''}`
    + (chosen ? `\nInterview: ${fmtDateTime(chosen.scheduledAt)} with ${chosen.interviewer}` : '');

  const save = useMutation({
    mutationFn: async () => {
      for (const remark of buildNotes(title, items, answers)) {
        await api.post(`/candidates/${candidateId}/remarks`, { type: 'INTERVIEW', referenceNo: null, remark });
      }
    },
    onSuccess: () => {
      toast('success', 'Interview questions and answers saved in the notes');
      setStopToken((n) => n + 1);
      setAnswers({});
      setActive(null);
      onSaved();
    },
    onError: (e) => toast('error', e.message),
  });

  const onSpoken = (spoken: string, lang: Parameters<typeof appendDictation>[2]) => {
    const key = activeRef.current;
    if (!key) return;
    setAnswers((prev) => ({ ...prev, [key]: appendDictation(prev[key] ?? '', spoken, lang, MAX_ANSWER) }));
  };

  const next = () => {
    const idx = items.findIndex((i) => i.key === active);
    setActive(items[Math.min(items.length - 1, idx + 1)]?.key ?? null);
  };

  let lastSection = '';
  return (
    <section id="interview-qa" className="panel scroll-mt-6 p-5">
      <div className="mb-3 flex items-center justify-between gap-2">
        <h2 className="flex items-center gap-2 text-[15px] font-semibold">
          <ClipboardList size={16} className="text-ink-3" /> Interview questions &amp; answers
        </h2>
        <span className="text-[11px] text-ink-3">HR team only</span>
      </div>

      {interviews.length > 0 && (
        <label className="mb-3 block">
          <span className="label">Interview</span>
          <select className="input" value={interviewId ?? ''} onChange={(e) => pick(e.target.value ? Number(e.target.value) : null)} aria-label="Interview">
            <option value="">No particular interview</option>
            {interviews.map((i) => (
              <option key={i.id} value={i.id}>
                {fmtDateTime(i.scheduledAt)} · {i.roundName && i.roundName !== 'Interview' ? i.roundName : 'Round not set'} · with {i.interviewer}
              </option>
            ))}
          </select>
          {chosen && roundOf(chosen) === undefined && <span className="mt-1 block text-xs text-ink-3">This interview has no round set. Pick HR, AO or MD below.</span>}
        </label>
      )}

      <div className="flex flex-wrap items-center gap-1.5" role="radiogroup" aria-label="Round">
        {(guide.data?.rounds ?? []).map((r) => (
          <button
            key={r.key}
            type="button"
            role="radio"
            aria-checked={round === r.key}
            onClick={() => { setRound(r.key); setActive(null); }}
            className={clsx('rounded-lg px-2.5 py-1.5 text-xs font-semibold ring-1 transition',
              round === r.key ? 'bg-violet/15 text-violet ring-violet/30' : 'bg-panel text-ink-3 ring-line hover:text-ink')}
          >
            {r.key} round
          </button>
        ))}
      </div>
      {roundGuide && <p className="mt-2 text-xs text-ink-3">{roundGuide.focus}</p>}

      {guide.isLoading && <div className="mt-4 flex justify-center"><Spinner /></div>}
      {guide.isError && <p className="mt-4 text-sm text-bad">Could not load the questions. Try again later.</p>}
      {guide.data && !postGuide && (
        <p className="mt-3 rounded-lg bg-raised px-3 py-2 text-xs text-ink-3">
          {position ? `There is no separate question list for "${position}".` : 'This candidate has no post (sub-work) set, so only the round questions are shown.'}
        </p>
      )}

      {items.length > 0 && (
        <>
          <div className="mt-4 rounded-xl border border-line bg-card p-3">
            <DictationButton stopToken={stopToken} onText={onSpoken} />
            <p className="mt-2 text-[11px] text-ink-3">
              {active ? 'Speaking now types under the highlighted question. Tap another question, or Next, to move on; the microphone stays on.'
                : 'Tap a question first, then press Speak. The words are typed under that question.'}
            </p>
          </div>

          <ol className="mt-3 space-y-2">
            {items.map((it, n) => {
              const showSection = it.section !== lastSection;
              lastSection = it.section;
              const on = active === it.key;
              return (
                <li key={it.key}>
                  {showSection && <p className="mb-1.5 mt-2 text-[11px] font-semibold uppercase tracking-wide text-ink-2">{it.section}</p>}
                  <div className={clsx('rounded-xl border px-3 py-2.5 transition', on ? 'border-info bg-info/5' : 'border-line/60 bg-card')}>
                    <button type="button" className="flex w-full items-start gap-2 text-left" onClick={() => setActive(it.key)} aria-pressed={on}>
                      <span className="mt-0.5 text-xs font-semibold text-ink-3">{n + 1}.</span>
                      <span className="text-sm font-medium text-ink">{it.question}</span>
                    </button>
                    <textarea
                      className="input mt-2 min-h-[56px] text-sm"
                      maxLength={MAX_ANSWER}
                      placeholder="Answer (speak or type)…"
                      aria-label={`Answer ${n + 1}`}
                      value={answers[it.key] ?? ''}
                      onFocus={() => setActive(it.key)}
                      onChange={(e) => setAnswers((p) => ({ ...p, [it.key]: e.target.value }))}
                    />
                    {on && (
                      <button type="button" className="btn-ghost mt-1 px-2 py-1 text-xs" onClick={next}>
                        Next question <ChevronRight size={13} />
                      </button>
                    )}
                  </div>
                </li>
              );
            })}
          </ol>

          <div className="mt-4 flex items-center justify-between gap-2">
            <span className="text-[11px] text-ink-3">{answered} of {items.length} answered. Only answered questions are saved.</span>
            <button className="btn-primary" disabled={answered === 0 || save.isPending} onClick={() => save.mutate()}>
              {save.isPending ? <Spinner size={14} /> : <Check size={14} />} Save to notes
            </button>
          </div>
        </>
      )}
    </section>
  );
}
