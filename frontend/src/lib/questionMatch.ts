/**
 * Works out which question of the list an interviewer just asked out loud, from the words the speech service heard.
 * The match is on the important words only (small words like "the", "you", "how" are ignored), so the interviewer
 * does not have to read the question word for word.
 */

const STOP = new Set(
  ('a an the is are was were am be been to of in on at by for from with and or but if so as it its this that these those ' +
    'i me my we us our you your he she they them their do does did done will would can could should may might shall ' +
    'what how which who whom whose when where why any some please about than then there here very also just ' +
    'have has had having not no yes ok okay').split(' '),
);

/** A question starts with one of these. An answer that repeats the question's words ("my expected salary is...") does not. */
const CUES = new Set(
  ('what how why which tell can could are is do did does have has any when where who will would explain describe give ' +
    'next question please also and so now ok okay').split(' '),
);
const soundsLikeAQuestion = (spoken: string) =>
  spoken.toLowerCase().replace(/[^a-z\s]/g, ' ').split(/\s+/).filter(Boolean).slice(0, 3).some((w) => CUES.has(w));

const stem = (w: string) => (w.length > 4 && w.endsWith('s') ? w.slice(0, -1) : w);

/** The important words of a sentence, lower case, without punctuation. */
export function keyWords(text: string): string[] {
  return text
    .toLowerCase()
    .replace(/[^a-z0-9\s]/g, ' ')
    .split(/\s+/)
    .filter((w) => w && !STOP.has(w))
    .map(stem);
}

/**
 * The words that identify a question: its first sentence, without the bracketed examples. "What is your typing speed?
 * (Please give a small typing test.)" is recognised by "what is your typing speed".
 */
export function questionWords(question: string): string[] {
  const noBrackets = question.replace(/\([^)]*\)/g, ' ');
  const first = noBrackets.split(/(?<=[.?!])\s+/)[0] ?? noBrackets;
  return keyWords(first);
}

/**
 * The index of the question that the spoken words are asking, or -1. A question matches when most of its important
 * words were said (so a longer answer that only mentions a word or two does not match).
 */
export function matchQuestion(spoken: string, questions: string[]): number {
  const said = new Set(keyWords(spoken));
  if (said.size < 2 || !soundsLikeAQuestion(spoken)) return -1;
  let best = -1;
  let bestScore = 0;
  questions.forEach((q, i) => {
    const qw = new Set(questionWords(q));
    if (qw.size < 2) return;
    let hit = 0;
    qw.forEach((w) => {
      if (said.has(w)) hit += 1;
    });
    const recall = hit / qw.size;
    const precision = hit / said.size;
    if (hit >= 2 && recall >= 0.55 && precision >= 0.4 && recall + precision > bestScore) {
      best = i;
      bestScore = recall + precision;
    }
  });
  return best;
}

/** The important words of a question that were not said yet (the speech service often cuts a question in two). */
export function unsaidWords(spoken: string, question: string): Set<string> {
  const said = new Set(keyWords(spoken));
  return new Set(questionWords(question).filter((w) => !said.has(w)));
}

/** True when a short piece of speech is only the rest of the question that was just recognised. */
export function isRestOfQuestion(spoken: string, left: Set<string>): boolean {
  if (left.size === 0) return false;
  const words = keyWords(spoken);
  return words.length > 0 && words.length <= 5 && words.every((w) => left.has(w));
}
