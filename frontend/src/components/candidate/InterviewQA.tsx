import { useEffect, useMemo, useRef, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import clsx from 'clsx';
import { Check, ChevronDown, ClipboardList, ChevronRight, Mic } from 'lucide-react';
import { api } from '../../lib/api';
import { useToast } from '../../lib/toast';
import type { Interview, QuestionGuide } from '../../lib/types';
import { fmtDateTime } from '../../lib/format';
import { Spinner } from '../ui/States';
import { DictationButton } from '../ui/DictationButton';
import { appendDictation } from '../../lib/dictation';
import { isRestOfQuestion, matchQuestion, unsaidWords } from '../../lib/questionMatch';

const MAX_ANSWER = 700;

type Item = { key: string; section: string; question: string; questionTa: string };
type QLang = 'both' | 'ta' | 'en';
const QLANGS: { value: QLang; label: string }[] = [
  { value: 'both', label: 'தமிழ் + English' },
  { value: 'ta', label: 'தமிழ்' },
  { value: 'en', label: 'English' },
];
const QLANG_KEY = 'hrms.questionLang';
const savedQLang = (): QLang => {
  try {
    const v = localStorage.getItem(QLANG_KEY);
    if (v === 'both' || v === 'ta' || v === 'en') return v;
  } catch {
    /* storage can be blocked */
  }
  return 'both';
};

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

/** The questions that were answered, with their answers, for the report. */
export function buildEntries(items: Item[], answers: Record<string, string>): { question: string; questionTa: string | null; answer: string }[] {
  return items
    .filter((i) => (answers[i.key] ?? '').trim())
    .map((i) => ({ question: i.question, questionTa: i.questionTa || null, answer: answers[i.key].trim() }));
}

/** The summary box is kept with the answers under this key, so the microphone can write into it like into a question. */
const SUMMARY = '__summary';

/**
 * Interview Q&A on the candidate's profile: the questions for the round and for the post, and one microphone.
 * Switch the microphone on and ask the questions out loud: when the interviewer says a question from the list, that
 * question opens and what the candidate says next is written under it. A question can also be tapped to open it.
 * Each question opens and closes. Saving makes an Interview report (the answered questions and a summary), which is
 * listed under "Interview reports" on the profile.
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
  const queryClient = useQueryClient();
  const guide = useQuery({ queryKey: ['question-guide'], queryFn: () => api.get<QuestionGuide>('/interviews/question-guide'), staleTime: 3_600_000 });
  const [interviewId, setInterviewId] = useState<number | null>(() => defaultInterview(interviews)?.id ?? null);
  const chosen = interviews.find((i) => i.id === interviewId);
  const [round, setRound] = useState(() => roundKey(defaultInterview(interviews)));
  const [answers, setAnswers] = useState<Record<string, string>>({});
  const store = useRef<Record<string, string>>({});
  const [active, setActive] = useState<string | null>(null);
  const [open, setOpen] = useState<Set<string>>(new Set());
  const [stopToken, setStopToken] = useState(0);
  const activeRef = useRef<string | null>(null);
  activeRef.current = active;
  // the last few pieces of speech, so a question that arrived in two pieces can be taken back out of an answer
  const recent = useRef<{ key: string | null; before: string; text: string }[]>([]);
  const left = useRef<{ words: Set<string>; at: number } | null>(null);
  const [heardQuestion, setHeardQuestion] = useState<string | null>(null);
  const [qlang, setQlang] = useState<QLang>(savedQLang);
  const chooseQlang = (v: QLang) => {
    setQlang(v);
    try {
      localStorage.setItem(QLANG_KEY, v);
    } catch {
      /* storage can be blocked */
    }
  };

  const setAll = (next: Record<string, string>) => {
    store.current = next;
    setAnswers(next);
  };
  const activate = (key: string | null) => {
    setActive(key);
    if (key) setOpen((p) => new Set(p).add(key));
  };
  const toggle = (key: string) => {
    if (open.has(key)) {
      setOpen((p) => {
        const n = new Set(p);
        n.delete(key);
        return n;
      });
      if (active === key) setActive(null);
    } else {
      activate(key);
    }
  };

  const pick = (id: number | null) => {
    setInterviewId(id);
    const iv = interviews.find((i) => i.id === id);
    if (iv) setRound(roundKey(iv));
    setActive(null);
    setOpen(new Set());
    recent.current = [];
    left.current = null;
  };
  useEffect(() => {
    if (focus) pick(focus.id);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [focus?.n]);

  const roundGuide = guide.data?.rounds.find((r) => r.key === round);
  const postGuide = guide.data?.posts.find((p) => position && p.post.toLowerCase() === position.trim().toLowerCase());
  const items: Item[] = useMemo(() => [
    ...(roundGuide ? roundGuide.questions.map((q, i) => ({ key: `r${round}-${i}`, section: `${roundGuide.key} round`, question: q, questionTa: roundGuide.questionsTa?.[i] ?? '' })) : []),
    ...(postGuide ? postGuide.questions.map((q, i) => ({ key: `p-${i}`, section: `${postGuide.post} post`, question: q, questionTa: postGuide.questionsTa?.[i] ?? '' })) : []),
  ], [roundGuide, postGuide, round]);
  const itemsRef = useRef(items);
  itemsRef.current = items;

  const answered = items.filter((i) => (answers[i.key] ?? '').trim()).length;

  const save = useMutation({
    mutationFn: () =>
      api.post(`/candidates/${candidateId}/interview-reports`, {
        interviewId: chosen?.id ?? null,
        interviewLabel: chosen ? `${fmtDateTime(chosen.scheduledAt)} with ${chosen.interviewer}` : null,
        round: roundGuide?.title ?? null,
        post: postGuide?.post ?? null,
        summary: (store.current[SUMMARY] ?? '').trim() || null,
        totalQuestions: items.length,
        entries: buildEntries(items, store.current),
      }),
    onSuccess: () => {
      toast('success', 'Interview report saved. See it under Interview reports.');
      void queryClient.invalidateQueries({ queryKey: ['interview-reports', candidateId] });
      setStopToken((n) => n + 1);
      setAll({});
      setActive(null);
      setOpen(new Set());
      recent.current = [];
      left.current = null;
      onSaved();
    },
    onError: (e) => toast('error', e.message),
  });

  /** Each finished piece of speech is either the interviewer asking one of the questions, or part of an answer. */
  const onSpoken = (spoken: string, lang: Parameters<typeof appendDictation>[2]) => {
    const list = itemsRef.current;
    // the speech service often cuts a question in two: the second half is not an answer
    if (left.current && Date.now() - left.current.at < 5000 && isRestOfQuestion(spoken, left.current.words)) {
      left.current = { words: left.current.words, at: Date.now() };
      return;
    }
    const key = activeRef.current;
    recent.current = [...recent.current, { key, before: key ? store.current[key] ?? '' : '', text: spoken }].slice(-3);
    // is the last piece, or the last two or three pieces together, one of the questions?
    for (let k = 1; k <= recent.current.length; k++) {
      const tail = recent.current.slice(-k);
      const idx = matchQuestion(tail.map((t) => t.text).join(' '), list.map((q) => q.question), list.map((q) => q.questionTa));
      if (idx < 0) continue;
      // take the question's words back out of the answer they were just written into
      const next = { ...store.current };
      [...tail].reverse().forEach((t) => {
        if (t.key) next[t.key] = t.before;
      });
      setAll(next);
      left.current = { words: unsaidWords(tail.map((t) => t.text).join(' '), list[idx].question, list[idx].questionTa), at: Date.now() };
      recent.current = [];
      setHeardQuestion(qlang === 'en' || !list[idx].questionTa ? list[idx].question : list[idx].questionTa);
      activate(list[idx].key);
      return;
    }
    if (!key) return; // spoken before any question: nothing to write it under
    setAll({ ...store.current, [key]: appendDictation(store.current[key] ?? '', spoken, lang, key === SUMMARY ? 1500 : MAX_ANSWER) });
  };

  const next = () => {
    const idx = items.findIndex((i) => i.key === active);
    const target = items[Math.min(items.length - 1, idx + 1)]?.key ?? null;
    if (active && target !== active) {
      setOpen((p) => {
        const n = new Set(p);
        n.delete(active);
        return n;
      });
    }
    activate(target);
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
            onClick={() => { setRound(r.key); setActive(null); setOpen(new Set()); recent.current = []; }}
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
            <p className="mt-2 flex items-start gap-1.5 text-[11px] text-ink-3">
              <Mic size={12} className="mt-0.5 shrink-0" />
              <span>
                Press Speak, then ask the questions out loud in Tamil or English. When you say a question from the list, it opens by itself and
                what the candidate answers is written under it. Choose <strong>தமிழ்</strong> next to Speak when you ask and the candidate answers in Tamil.
                You can also tap a question to open it.
              </span>
            </p>
            {heardQuestion && <p className="mt-1.5 rounded-lg bg-info/10 px-2.5 py-1.5 text-xs text-info" aria-live="polite">Heard the question: “{heardQuestion}”</p>}
          </div>

          <div className="mt-3 flex items-center justify-between">
            <span className="flex items-center gap-2">
              <span className="text-[11px] text-ink-3">{answered} of {items.length} answered</span>
              <select className="input w-auto py-1 text-[11px]" aria-label="Question language" value={qlang} onChange={(e) => chooseQlang(e.target.value as QLang)}>
                {QLANGS.map((l) => <option key={l.value} value={l.value}>{l.label}</option>)}
              </select>
            </span>
            <span className="flex gap-1">
              <button type="button" className="btn-ghost px-2 py-1 text-[11px]" onClick={() => setOpen(new Set(items.map((i) => i.key)))}>Open all</button>
              <button type="button" className="btn-ghost px-2 py-1 text-[11px]" onClick={() => { setOpen(new Set()); setActive(null); }}>Close all</button>
            </span>
          </div>

          <ol className="mt-2 space-y-2">
            {items.map((it, n) => {
              const showSection = it.section !== lastSection;
              lastSection = it.section;
              const on = active === it.key;
              const isOpen = open.has(it.key);
              const text = answers[it.key] ?? '';
              return (
                <li key={it.key}>
                  {showSection && <p className="mb-1.5 mt-2 text-[11px] font-semibold uppercase tracking-wide text-ink-2">{it.section}</p>}
                  <div className={clsx('rounded-xl border transition', on ? 'border-info bg-info/5' : 'border-line/60 bg-card')}>
                    <button
                      type="button"
                      className="flex w-full items-start gap-2 px-3 py-2.5 text-left"
                      onClick={() => toggle(it.key)}
                      aria-expanded={isOpen}
                      aria-label={`Question ${n + 1}: ${it.question}`}
                    >
                      <span className="mt-0.5 text-xs font-semibold text-ink-3">{n + 1}.</span>
                      <span className="min-w-0 flex-1">
                        {qlang !== 'en' && it.questionTa ? (
                          <>
                            <span className="block text-sm font-medium text-ink">{it.questionTa}</span>
                            {qlang === 'both' && <span className="block text-xs text-ink-3">{it.question}</span>}
                          </>
                        ) : (
                          <span className="block text-sm font-medium text-ink">{it.question}</span>
                        )}
                        {!isOpen && text.trim() && <span className="mt-0.5 block truncate text-xs text-ink-3">{text}</span>}
                      </span>
                      {text.trim() && <Check size={14} className="mt-0.5 shrink-0 text-good" aria-label="Answered" />}
                      {on && <span className="mt-1 h-2 w-2 shrink-0 animate-pulse rounded-full bg-bad" title="The answer is written here" />}
                      <ChevronDown size={15} className={clsx('mt-0.5 shrink-0 text-ink-3 transition', isOpen && 'rotate-180')} />
                    </button>
                    {isOpen && (
                      <div className="px-3 pb-2.5">
                        <textarea
                          className="input min-h-[56px] text-sm"
                          maxLength={MAX_ANSWER}
                          placeholder="Answer (speak or type)…"
                          aria-label={`Answer ${n + 1}`}
                          value={text}
                          onFocus={() => setActive(it.key)}
                          onChange={(e) => setAll({ ...store.current, [it.key]: e.target.value })}
                        />
                        {on && (
                          <button type="button" className="btn-ghost mt-1 px-2 py-1 text-xs" onClick={next}>
                            Next question <ChevronRight size={13} />
                          </button>
                        )}
                      </div>
                    )}
                  </div>
                </li>
              );
            })}
          </ol>

          <div className={clsx('mt-4 rounded-xl border px-3 py-2.5 transition', active === SUMMARY ? 'border-info bg-info/5' : 'border-line/60 bg-card')}>
            <label className="block">
              <span className="label">Summary of the interview (optional)</span>
              <textarea
                className="input min-h-[64px] text-sm"
                maxLength={1500}
                placeholder="Overall: strengths, concerns, result. You can speak this too: tap here, then press Speak."
                aria-label="Summary"
                value={answers[SUMMARY] ?? ''}
                onFocus={() => setActive(SUMMARY)}
                onChange={(e) => setAll({ ...store.current, [SUMMARY]: e.target.value })}
              />
            </label>
          </div>

          <div className="mt-4 flex items-center justify-between gap-2">
            <span className="text-[11px] text-ink-3">Only the answered questions go into the report. It is saved under Interview reports.</span>
            <button className="btn-primary" disabled={(answered === 0 && !(answers[SUMMARY] ?? '').trim()) || save.isPending} onClick={() => save.mutate()}>
              {save.isPending ? <Spinner size={14} /> : <Check size={14} />} Save report
            </button>
          </div>
        </>
      )}
    </section>
  );
}
