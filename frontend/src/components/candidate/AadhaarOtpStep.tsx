import { useEffect, useState } from 'react';
import { useMutation } from '@tanstack/react-query';
import { CheckCircle2, Mail } from 'lucide-react';
import { api } from '../../lib/api';
import { Spinner } from '../ui/States';

interface OtpSent {
  sentTo: string;
  expiresInSeconds: number;
  resendInSeconds: number;
}

const clockText = (s: number) => `${Math.floor(s / 60)}:${String(s % 60).padStart(2, '0')}`;

/**
 * The candidate confirms the Aadhaar check with a one-time code the portal emails them.
 * It is the portal's own code, not a UIDAI Aadhaar OTP, and the wording says so.
 */
export function AadhaarOtpStep({ candidateId }: { candidateId: number }) {
  const [sent, setSent] = useState<OtpSent | null>(null);
  const [sentAt, setSentAt] = useState(0);
  const [now, setNow] = useState(() => Date.now());
  const [code, setCode] = useState('');

  useEffect(() => {
    if (!sent) return;
    const timer = setInterval(() => setNow(Date.now()), 1000);
    return () => clearInterval(timer);
  }, [sent]);

  const confirm = useMutation({
    mutationFn: () => api.post(`/candidates/${candidateId}/aadhaar-otp/confirm`, { code }),
  });

  const send = useMutation({
    mutationFn: () => api.post<OtpSent>(`/candidates/${candidateId}/aadhaar-otp`),
    onSuccess: (result) => {
      setSent(result);
      setSentAt(Date.now());
      setNow(Date.now());
      setCode('');
      confirm.reset();
    },
  });

  const elapsed = Math.max(0, Math.floor((now - sentAt) / 1000));
  const expiresIn = sent ? Math.max(0, sent.expiresInSeconds - elapsed) : 0;
  const resendIn = sent ? Math.max(0, sent.resendInSeconds - elapsed) : 0;
  const error = send.error?.message ?? confirm.error?.message;

  return (
    <fieldset className="rounded-xl border border-line px-4 py-3">
      <legend className="label px-1">Candidate confirmation (email OTP)</legend>
      {confirm.isSuccess ? (
        <p className="flex items-center gap-2 text-sm text-[#6fd99a]">
          <CheckCircle2 size={16} /> Candidate confirmed. Press Save to record it.
        </p>
      ) : (
        <div className="space-y-3">
          <p className="text-xs text-ink-3">A 6 digit code is emailed to the candidate. This is the portal's own code, not an Aadhaar (UIDAI) OTP.</p>
          {sent && (
            <>
              <p className="text-xs text-ink-2">
                Code sent to {sent.sentTo}. {expiresIn > 0 ? `Expires in ${clockText(expiresIn)}` : 'Expired, send a new one.'}
              </p>
              <div className="flex items-center gap-2">
                <input
                  className="input w-40 text-center font-mono text-lg tracking-[0.4em]"
                  inputMode="numeric"
                  autoComplete="one-time-code"
                  maxLength={6}
                  placeholder="000000"
                  aria-label="6 digit code"
                  value={code}
                  onChange={(e) => setCode(e.target.value.replace(/\D/g, '').slice(0, 6))}
                />
                <button type="button" className="btn-primary" disabled={code.length !== 6 || expiresIn === 0 || confirm.isPending} onClick={() => confirm.mutate()}>
                  {confirm.isPending && <Spinner size={14} />} Verify OTP
                </button>
              </div>
            </>
          )}
          <button type="button" className="btn-secondary px-3 py-1.5" disabled={send.isPending || resendIn > 0} onClick={() => send.mutate()}>
            {send.isPending ? <Spinner size={14} /> : <Mail size={14} />}
            {!sent ? 'Send OTP' : resendIn > 0 ? `Resend in ${resendIn}s` : 'Resend OTP'}
          </button>
          {error && <p className="text-sm text-bad">{error}</p>}
        </div>
      )}
    </fieldset>
  );
}
