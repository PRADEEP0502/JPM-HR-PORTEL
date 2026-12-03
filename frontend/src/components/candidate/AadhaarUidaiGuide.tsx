import { ExternalLink } from 'lucide-react';

const STEPS = [
  'The candidate opens myAadhaar on their own phone and logs in with their Aadhaar number.',
  'UIDAI sends an OTP to the Aadhaar-linked mobile. The candidate types it there; do not ask them for it.',
  'They choose Download Aadhaar, tick masked Aadhaar and share the PDF with you.',
  'Scan its QR code with the UIDAI Aadhaar QR Scanner app and compare name, photo and date of birth with the application.',
  'Record the result below with "DigiLocker / e-Aadhaar checked" or "QR code scanned".',
];

/** How HR checks an Aadhaar using UIDAI's own OTP login. The portal never sees the OTP or the full number. */
export function AadhaarUidaiGuide() {
  return (
    <div className="rounded-xl border border-info/40 bg-info/10 px-4 py-3">
      <p className="text-sm font-semibold text-ink">Verify with UIDAI OTP (free)</p>
      <ol className="mt-2 list-decimal space-y-1 pl-4 text-xs text-ink-2">
        {STEPS.map((step) => (
          <li key={step}>{step}</li>
        ))}
      </ol>
      <a className="btn-secondary mt-3 inline-flex px-3 py-1.5" href="https://myaadhaar.uidai.gov.in/" target="_blank" rel="noopener noreferrer">
        <ExternalLink size={14} /> Open myAadhaar
      </a>
    </div>
  );
}
