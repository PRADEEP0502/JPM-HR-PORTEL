/**
 * Works out which question of the list an interviewer just asked out loud, from the words the speech service heard.
 * The match is on the important words only (small words like "the", "you", "how" are ignored), so the interviewer
 * does not have to read the question word for word. It works for English and for Tamil: Tamil words change their
 * ending a lot ("வேலை", "வேலையில்", "வேலைக்கு"), so a Tamil word is compared by its first letters.
 */

const STOP = new Set(
  ('a an the is are was were am be been to of in on at by for from with and or but if so as it its this that these those ' +
    'i me my we us our you your he she they them their do does did done will would can could should may might shall ' +
    'what how which who whom whose when where why any some please about than then there here very also just ' +
    'have has had having not no yes ok okay').split(' '),
);

/** Question words in Tamil. They are in almost every Tamil question, so they are not used to tell questions apart. */
const TA_QUESTION_WORDS = [
  'என்ன', 'ஏன்', 'எப்படி', 'எப்போது', 'எப்ப', 'எந்த', 'எவ்வளவு', 'எத்தனை', 'யார்', 'எங்கே', 'எங்க',
  'சொல்லுங்கள்', 'சொல்லுங்க', 'கூறுங்கள்', 'விளக்குங்கள்', 'கொடுங்கள்',
];
/** Small Tamil words (you, your, we, one, and, or ...). */
const TA_STOP = [
  'உங்கள்', 'உங்களை', 'உங்க', 'நீங்கள்', 'நீங்க', 'நீ', 'உன்', 'நான்', 'என்', 'எனக்கு', 'எங்கள்', 'எங்களிடம்', 'நாங்கள்',
  'ஒரு', 'இந்த', 'அந்த', 'மற்றும்', 'அல்லது', 'இல்லை', 'ஆம்', 'சரி', 'பற்றி', 'பற்றியும்', 'இப்போது', 'ஏதாவது',
];

const TAMIL = /[஀-௿]/;
/** Tamil is compared by the first four characters (a letter and its vowel sign each count as one). */
const taStem = (w: string) => Array.from(w).slice(0, 4).join('');
const TA_STOP_STEMS = new Set([...TA_STOP, ...TA_QUESTION_WORDS].map(taStem));
const TA_QUESTION_STEMS = new Set(TA_QUESTION_WORDS.map(taStem));

/** A question starts with one of these. An answer that repeats the question's words ("my expected salary is...") does not. */
const CUES = new Set(
  ('what how why which tell can could are is do did does have has any when where who will would explain describe give ' +
    'next question please also and so now ok okay').split(' '),
);

const words = (text: string) => text.toLowerCase().match(/[\p{L}\p{M}0-9]+/gu) ?? [];

const soundsLikeAQuestion = (spoken: string) => {
  const w = words(spoken);
  const latin = w.filter((x) => !TAMIL.test(x)).slice(0, 3).some((x) => CUES.has(x));
  // in Tamil the question word can be anywhere, or the verb ends in the question sound "ஆ" (முடியுமா, இருக்கிறதா)
  const tamil = w.filter((x) => TAMIL.test(x)).some((x) => TA_QUESTION_STEMS.has(taStem(x)) || x.endsWith('ா'));
  return latin || tamil;
};

const stem = (w: string) => (w.length > 4 && w.endsWith('s') ? w.slice(0, -1) : w);

/** The important words of a sentence (English words, or the first letters of Tamil words), without punctuation. */
export function keyWords(text: string): string[] {
  return words(text).flatMap((w) => {
    if (TAMIL.test(w)) {
      const s = taStem(w);
      return TA_STOP_STEMS.has(s) ? [] : [s];
    }
    return STOP.has(w) ? [] : [stem(w)];
  });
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
 * words were said (so a longer answer that only mentions a word or two does not match). Each question can be given in
 * a second language: `questions[i]` and `others[i]` (for example the English and the Tamil wording).
 */
export function matchQuestion(spoken: string, questions: string[], others?: string[]): number {
  const said = new Set(keyWords(spoken));
  if (said.size < 1 || !soundsLikeAQuestion(spoken)) return -1;
  let best = -1;
  let bestScore = 0;
  questions.forEach((q, i) => {
    const o = others?.[i];
    // the question without its examples, and the whole question: the interviewer may read either
    for (const [text, whole] of [[q, false], [q, true], [o, false], [o, true]] as [string | undefined, boolean][]) {
      if (!text) continue;
      const qw = new Set(whole ? keyWords(text) : questionWords(text));
      if (qw.size < 1) continue;
      let hit = 0;
      qw.forEach((w) => {
        if (said.has(w)) hit += 1;
      });
      const tamil = TAMIL.test(text);
      const recall = hit / qw.size;
      const precision = hit / said.size;
      if (hit >= Math.min(2, qw.size) && recall >= (tamil ? 0.5 : 0.55) && precision >= (tamil ? 0.35 : 0.4) && recall + precision > bestScore) {
        best = i;
        bestScore = recall + precision;
      }
    }
  });
  return best;
}

/** The important words of a question that were not said yet (the speech service often cuts a question in two). */
export function unsaidWords(spoken: string, question: string, other?: string): Set<string> {
  const said = new Set(keyWords(spoken));
  const wanted = TAMIL.test(spoken) && other ? other : question;
  return new Set(questionWords(wanted).filter((w) => !said.has(w)));
}

/** True when a short piece of speech is only the rest of the question that was just recognised. */
export function isRestOfQuestion(spoken: string, left: Set<string>): boolean {
  if (left.size === 0) return false;
  const w = keyWords(spoken);
  return w.length > 0 && w.length <= 5 && w.every((x) => left.has(x));
}
