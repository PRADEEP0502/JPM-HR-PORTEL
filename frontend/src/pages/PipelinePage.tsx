import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useOpenOnClick } from '../lib/clickable';
import { useQuery } from '@tanstack/react-query';
import clsx from 'clsx';
import { ArrowRightLeft, ChevronDown, RefreshCcw } from 'lucide-react';
import { api } from '../lib/api';
import { useDepartments } from '../lib/queries';
import { STATUS_HELP, applicationTone, fmtDate, toneHex } from '../lib/format';
import type { ApplicationStatus, CandidateListItem } from '../lib/types';
import { RatingPill } from '../components/ui/Pill';
import { ErrorState, LoadingBlock } from '../components/ui/States';
import { StatusModal, type StatusTarget } from '../components/modals/CandidateModals';

interface PipelineColumn {
  status: ApplicationStatus;
  label: string;
  count: number;
  candidates: CandidateListItem[];
}

const LIMIT = 25;

/** Recruitment pipeline: active candidates per status. Moving a card uses the normal, audited status update. */
export default function PipelinePage() {
  const { data: departments } = useDepartments();
  const [departmentId, setDepartmentId] = useState('');
  const [statusTarget, setStatusTarget] = useState<StatusTarget | null>(null);
  const query = useQuery({
    queryKey: ['pipeline', departmentId],
    queryFn: () => api.get<PipelineColumn[]>('/pipeline', { departmentId: departmentId || undefined, limit: LIMIT }),
  });

  return (
    <div className="space-y-4">
      <section className="panel flex flex-wrap items-center gap-3 p-4">
        <select className="input w-auto min-w-[220px]" aria-label="Department" value={departmentId} onChange={(e) => setDepartmentId(e.target.value)}>
          <option value="">All departments</option>
          {departments?.map((d) => <option key={d.id} value={d.id}>{d.name}</option>)}
          <option value="0">Unassigned</option>
        </select>
        <p className="flex-1 text-sm text-ink-3">
          Active candidates only (archived are hidden). Each column shows the {LIMIT} most recently updated. Use “What is this?” under a heading to see what the stage means.
        </p>
        <button className="btn-secondary" onClick={() => query.refetch()} disabled={query.isFetching}>
          <RefreshCcw size={15} className={clsx(query.isFetching && 'animate-spin')} /> Refresh
        </button>
      </section>

      {query.isLoading ? (
        <LoadingBlock label="Loading pipeline…" />
      ) : query.error || !query.data ? (
        <ErrorState error={query.error} onRetry={() => query.refetch()} />
      ) : (
        <div className="-mx-4 overflow-x-auto px-4 pb-2 sm:-mx-6 sm:px-6 lg:-mx-8 lg:px-8">
          <div className="flex items-start gap-4" style={{ minWidth: `${query.data.length * 272}px` }}>
            {query.data.map((col) => (
              <StageColumn key={col.status} col={col} onMove={setStatusTarget} />
            ))}
          </div>
        </div>
      )}
      <StatusModal target={statusTarget} onClose={() => setStatusTarget(null)} />
    </div>
  );
}

/** One stage of the board: heading with count, a small "What is this?" toggle (closed by default), and its cards. */
function StageColumn({ col, onMove }: { col: PipelineColumn; onMove: (target: StatusTarget) => void }) {
  const openCard = useOpenOnClick();
  const [helpOpen, setHelpOpen] = useState(false);
  const helpId = `stage-help-${col.status}`;
  const color = toneHex[applicationTone[col.status]];
  // three layers: the heading tinted in the stage's colour, a darker well for the list, lighter cards on top
  return (
    <section className="panel flex w-64 shrink-0 flex-col overflow-hidden" aria-label={`${col.label}: ${col.count}`}>
      <header className="border-b border-line px-3 py-2.5" style={{ background: `${color}26`, boxShadow: `inset 0 3px 0 ${color}` }}>
        <div className="flex items-center justify-between gap-2">
          <span className="flex items-center gap-2 text-[13px] font-semibold uppercase tracking-[0.06em]">
            <span className="h-2.5 w-2.5 rounded-full" style={{ background: color }} aria-hidden />
            {col.label}
          </span>
          <Link to={`/candidates?applicationStatus=${col.status}`} className="rounded-md bg-canvas/60 px-2 py-0.5 text-xs tabular-nums text-ink-2 hover:text-ink" title="Open the full list">
            {col.count}
          </Link>
        </div>
        <button
          type="button"
          className="mt-1 inline-flex items-center gap-1 text-[11px] text-ink-2 transition hover:text-ink"
          aria-expanded={helpOpen}
          aria-controls={helpId}
          onClick={() => setHelpOpen((v) => !v)}
        >
          What is this? <ChevronDown size={12} className={clsx('transition', helpOpen && 'rotate-180')} />
        </button>
        {helpOpen && (
          <p id={helpId} className="mt-1.5 rounded-lg bg-canvas/60 px-2.5 py-2 text-xs leading-relaxed text-ink-2">
            {STATUS_HELP[col.status]}
          </p>
        )}
      </header>
      <ul className="max-h-[65vh] flex-1 space-y-2 overflow-y-auto bg-canvas/70 p-2">
        {col.candidates.length === 0 && <li className="px-2 py-6 text-center text-xs text-ink-3">No candidates</li>}
        {col.candidates.map((c) => (
          <li key={c.id} {...openCard(`/candidates/${c.id}`)} className="cursor-pointer rounded-xl border border-line bg-raised p-2.5 shadow-card transition hover:-translate-y-0.5 hover:border-brand/50">
            <Link to={`/candidates/${c.id}`} className="block font-medium text-ink hover:underline">{c.fullName}</Link>
            <p className="text-[11px] text-ink-3">
              <span className="font-mono">{c.candidateCode}</span> · {c.departmentName ?? 'Unassigned'}
            </p>
            <div className="mt-2 flex items-center justify-between gap-2">
              <RatingPill rating={c.profileRating} />
              <button
                className="btn-ghost px-1.5 py-1 text-xs"
                title="Change recruitment status"
                aria-label={`Change status of ${c.fullName}`}
                onClick={() => onMove({ id: c.id, name: c.fullName, code: c.candidateCode, applicationStatus: c.applicationStatus, verificationStatus: c.verificationStatus, joiningDate: c.joiningDate })}
              >
                <ArrowRightLeft size={14} /> Move
              </button>
            </div>
            <div className="mt-1 flex flex-wrap items-center justify-between gap-1 text-[11px] text-ink-3">
              <span>Applied {fmtDate(c.applicationDate)}</span>
              {c.joiningDate && (
                <span className="font-medium text-brand">
                  {c.applicationStatus === 'JOINED' ? 'Joined' : 'Joining'}: {fmtDate(c.joiningDate)}
                </span>
              )}
            </div>
          </li>
        ))}
        {col.count > col.candidates.length && (
          <li>
            <Link to={`/candidates?applicationStatus=${col.status}`} className="block rounded-lg px-2 py-1.5 text-center text-xs text-brand hover:underline">
              View all {col.count}
            </Link>
          </li>
        )}
      </ul>
    </section>
  );
}
