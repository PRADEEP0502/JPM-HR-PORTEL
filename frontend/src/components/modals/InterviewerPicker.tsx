import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { api } from '../../lib/api';

export interface InterviewerAccount {
  username: string;
  fullName: string;
  role: string;
  hasMobile: boolean;
}

const OTHER = '__other';

/** The accounts HR can pick as the interviewer (shared by every interview form). */
export function useInterviewerAccounts(enabled: boolean) {
  return useQuery({
    queryKey: ['interviewer-accounts'],
    queryFn: () => api.get<InterviewerAccount[]>('/interviewers'),
    enabled,
  });
}

/**
 * Choose the interviewer from the user accounts, shown as "Name (user ID) · role". The picked account is what the
 * interview and its WhatsApp message belong to. "Someone else" is for an outside person without an account.
 */
export function InterviewerPicker({ name, username, accounts, onChange }: {
  name: string;
  username: string | null;
  accounts: InterviewerAccount[] | undefined;
  onChange: (name: string, username: string | null) => void;
}) {
  const [typing, setTyping] = useState(false);
  const selected = username ? accounts?.find((a) => a.username === username) : undefined;
  const value = username ? username : typing || name.trim() ? OTHER : '';

  const choose = (v: string) => {
    if (v === '') {
      setTyping(false);
      onChange('', null);
    } else if (v === OTHER) {
      setTyping(true);
      onChange(username ? '' : name, null);
    } else {
      const a = accounts?.find((x) => x.username === v);
      setTyping(false);
      onChange(a?.fullName ?? '', v);
    }
  };

  return (
    <div>
      <label className="block">
        <span className="label">Interviewer *</span>
        <select className="input" value={value} onChange={(e) => choose(e.target.value)} aria-label="Interviewer">
          <option value="">Select the interviewer…</option>
          {username && !selected && <option value={username}>{name} ({username})</option>}
          {accounts?.map((a) => (
            <option key={a.username} value={a.username}>{a.fullName} ({a.username}) · {a.role}</option>
          ))}
          <option value={OTHER}>Someone else (type a name)</option>
        </select>
      </label>
      {value === OTHER && (
        <input className="input mt-2" maxLength={150} value={name} placeholder="Interviewer's name" aria-label="Interviewer name" onChange={(e) => onChange(e.target.value, null)} />
      )}
      <span className="mt-1 block text-xs text-ink-3">
        {selected
          ? selected.hasMobile
            ? `User ID ${selected.username}. The interview details can be sent to this person on WhatsApp.`
            : `User ID ${selected.username}. This account has no mobile number: add it in Settings → Users to send them the details on WhatsApp.`
          : value === OTHER
            ? 'No account: the details can be sent on WhatsApp only if you type their number when sending.'
            : 'Pick the user so the interview and its message go to the right person.'}
      </span>
    </div>
  );
}
