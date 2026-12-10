import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { MessageCircle, UserRound } from 'lucide-react';
import { api } from '../../lib/api';
import { useToast } from '../../lib/toast';
import type { CommunicationRecord, InterviewerDraft } from '../../lib/types';
import { Spinner } from '../ui/States';
import { CommStatusPill, Problems, WhatsAppBubble } from './Communication';

/** The same interview, sent to the interviewer on WhatsApp. HR reviews and presses send, like the candidate's message. */
export function InterviewerWhatsApp({ candidateId, interviewId }: { candidateId: number; interviewId: number }) {
  const toast = useToast();
  const qc = useQueryClient();
  const [typed, setTyped] = useState('');
  const [applied, setApplied] = useState('');
  const [prepared, setPrepared] = useState<CommunicationRecord | null>(null);

  const draft = useQuery({
    queryKey: ['interviewer-draft', candidateId, interviewId, applied],
    queryFn: () => api.post<InterviewerDraft>(`/candidates/${candidateId}/communications/interviewer-preview`, { interviewId, phone: applied || null }),
  });
  const refresh = () => {
    qc.invalidateQueries({ queryKey: ['communications', candidateId] });
    qc.invalidateQueries({ queryKey: ['candidate', candidateId] });
  };

  const open = useMutation({
    mutationFn: async (win: Window | null) => {
      try {
        const res = await api.post<{ communication: CommunicationRecord; url: string }>(`/candidates/${candidateId}/communications/whatsapp-interviewer`, {
          interviewId,
          phone: applied || null,
        });
        if (win) {
          win.opener = null;
          win.location.href = res.url;
        } else {
          window.location.href = res.url;
        }
        return res.communication;
      } catch (e) {
        win?.close();
        throw e;
      }
    },
    onSuccess: (c) => {
      setPrepared(c);
      refresh();
      toast('info', 'WhatsApp opened for the interviewer. Review it and press send in WhatsApp.');
    },
    onError: (e) => toast('error', e.message),
  });

  const markSent = useMutation({
    mutationFn: (id: number) => api.patch<CommunicationRecord>(`/communications/${id}/mark-sent`, {}),
    onSuccess: (c) => {
      setPrepared(c);
      refresh();
      toast('success', 'Marked as sent');
    },
    onError: (e) => toast('error', e.message),
  });

  const d = draft.data;
  return (
    <section className="space-y-3 rounded-xl border border-line px-4 py-3">
      <h3 className="flex items-center gap-2 text-sm font-semibold text-ink">
        <UserRound size={15} className="text-ink-3" /> Send to the interviewer{d?.interviewerName ? ` · ${d.interviewerName}` : ''}
      </h3>
      {draft.isLoading && <Spinner size={16} />}
      {draft.error && <p className="text-sm text-bad">{draft.error.message}</p>}
      {d && (
        <>
          <label className="block">
            <span className="label">Interviewer's WhatsApp number</span>
            <input
              className="input max-w-[220px]"
              inputMode="tel"
              maxLength={20}
              placeholder={d.accountMobile ?? 'e.g. 9876543210'}
              value={typed}
              onChange={(e) => setTyped(e.target.value)}
              onBlur={() => setApplied(typed.trim())}
            />
            <span className="mt-1 block text-xs text-ink-3">
              {d.accountMobile && !applied ? 'From their user account. Type another number to use it for this message only.' : d.number ? `Sending to ${d.number}` : 'Add it to their user account, or type it here.'}
            </span>
          </label>
          <Problems items={d.problems} />
          {d.message && (
            <>
              <p className="text-xs text-ink-3">Preview · the candidate's phone and email are not included</p>
              <WhatsAppBubble text={d.message} />
            </>
          )}
          {prepared ? (
            <div className="flex flex-wrap items-center gap-3 rounded-xl border border-line bg-card px-3 py-2.5 text-sm">
              <CommStatusPill status={prepared.status} />
              {prepared.status === 'PREPARED' ? (
                <>
                  <span className="flex-1 text-ink-2">WhatsApp was opened for the interviewer. Did you press send?</span>
                  <button className="btn-secondary py-1.5 text-xs" disabled={markSent.isPending} onClick={() => markSent.mutate(prepared.id)}>
                    {markSent.isPending && <Spinner size={13} />} Yes, I sent it
                  </button>
                </>
              ) : (
                <span className="flex-1 text-ink-2">Recorded as sent by you. WhatsApp click-to-chat cannot confirm delivery.</span>
              )}
            </div>
          ) : (
            <div className="flex justify-end">
              <button
                className="btn-primary bg-[#25d366] text-[#0b141a] hover:bg-[#2fe074]"
                disabled={!d.ready || open.isPending}
                // open the tab synchronously inside the click so pop-up blockers allow it
                onClick={() => open.mutate(window.open('about:blank', '_blank'))}
              >
                {open.isPending ? <Spinner size={15} /> : <MessageCircle size={15} />} Open WhatsApp for interviewer
              </button>
            </div>
          )}
        </>
      )}
    </section>
  );
}
