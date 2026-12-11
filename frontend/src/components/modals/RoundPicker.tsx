export const ROUNDS: { value: string; label: string; hint: string }[] = [
  { value: 'HR round', label: 'HR', hint: 'background, salary, notice period, attitude and fit' },
  { value: 'AO round', label: 'AO', hint: 'work knowledge, tools, accuracy and day-to-day handling' },
  { value: 'MD round', label: 'MD', hint: 'final round: long-term fit, responsibility and the offer' },
];

/** The empty round, or a name an older interview was saved with. */
export const normalizeRound = (r: string | null | undefined) => (!r || r === 'Interview' ? '' : r);

/**
 * Which round this is: HR, AO or MD. The interviewer's WhatsApp message then lists what that round should ask.
 */
export function RoundPicker({ value, onChange }: { value: string; onChange: (round: string) => void }) {
  const preset = ROUNDS.find((r) => r.value === value);
  return (
    <div>
      <label className="block">
        <span className="label">Round</span>
        <select className="input" value={value} onChange={(e) => onChange(e.target.value)} aria-label="Round">
          <option value="">Not set</option>
          {value && !preset && <option value={value}>{value}</option>}
          {ROUNDS.map((r) => <option key={r.value} value={r.value}>{r.label}</option>)}
        </select>
      </label>
      <span className="mt-1 block text-xs text-ink-3">
        {preset ? `The interviewer gets the ${preset.label} questions: ${preset.hint}.` : 'Pick HR, AO or MD so the interviewer gets what to ask.'}
      </span>
    </div>
  );
}
