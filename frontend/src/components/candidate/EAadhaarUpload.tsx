import { useState } from 'react';
import { useMutation } from '@tanstack/react-query';
import { FileCheck2 } from 'lucide-react';
import { api } from '../../lib/api';
import { useToast } from '../../lib/toast';
import { Spinner } from '../ui/States';

/** Upload the e-Aadhaar PDF downloaded from UIDAI; the server marks it verified only if every check passes. */
export function EAadhaarUpload({ candidateId, onVerified }: { candidateId: number; onVerified: () => void }) {
  const toast = useToast();
  const [file, setFile] = useState<File | null>(null);
  const [password, setPassword] = useState('');
  const [consent, setConsent] = useState(false);

  const verify = useMutation({
    mutationFn: () => {
      const form = new FormData();
      form.append('file', file as File);
      form.append('password', password);
      form.append('consent', String(consent));
      return api.upload(`/candidates/${candidateId}/aadhaar-verification/e-aadhaar`, form);
    },
    onSuccess: () => {
      toast('success', 'Aadhaar verified from the e-Aadhaar PDF');
      onVerified();
    },
  });

  return (
    <fieldset className="space-y-3 rounded-xl border border-line px-4 py-3">
      <legend className="label px-1">Auto verify with the e-Aadhaar PDF</legend>
      <input type="file" accept="application/pdf,.pdf" className="block w-full text-sm text-ink-2" aria-label="e-Aadhaar PDF"
        onChange={(e) => { setFile(e.target.files?.[0] ?? null); verify.reset(); }} />
      <input type="password" className="input" autoComplete="off" placeholder="PDF password" aria-label="PDF password"
        value={password} onChange={(e) => setPassword(e.target.value)} />
      <span className="block text-xs text-ink-3">Usually the first 4 letters of the name in capitals and the birth year. The PDF is not stored.</span>
      <label className="flex items-start gap-2 text-xs text-ink-2">
        <input type="checkbox" className="mt-0.5" checked={consent} onChange={(e) => setConsent(e.target.checked)} />
        The candidate agreed to this Aadhaar check
      </label>
      <button type="button" className="btn-primary" disabled={!file || !consent || verify.isPending} onClick={() => verify.mutate()}>
        {verify.isPending ? <Spinner size={14} /> : <FileCheck2 size={15} />} Verify PDF
      </button>
      {verify.error && <p className="text-sm text-bad">{verify.error.message}</p>}
    </fieldset>
  );
}
