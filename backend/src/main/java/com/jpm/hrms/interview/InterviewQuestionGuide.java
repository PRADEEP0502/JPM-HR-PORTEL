package com.jpm.hrms.interview;

import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The question guide an interviewer gets with the interview details.
 * <ul>
 *   <li>By round: who takes the round (HR, AO or MD) and what that round should ask. The round is picked when the
 *       interview is scheduled and stored in {@link Interview#getRoundName()}.</li>
 *   <li>By post: the questions for the post the candidate applied for (their position, e.g. "Data Entry").</li>
 * </ul>
 * Every list is short and in simple English; {@code questionsTa} is the same list in simple spoken Tamil, one to one
 * (the interviewer asks in Tamil on the candidate's profile). The WhatsApp message to the interviewer uses the English list.
 */
public final class InterviewQuestionGuide {

    public record Guide(String key, String title, String focus, List<String> questions, List<String> questionsTa) {}

    public record PostGuide(String post, List<String> questions, List<String> questionsTa) {}

    public static final List<Guide> GUIDES = List.of(
            new Guide("HR", "HR round", "Background, attitude and fit with the company",
                    List.of(
                            "Tell me about yourself and your family.",
                            "Why did you leave your last job, or why are you looking for a job now?",
                            "Why do you want to work with us?",
                            "What is your expected salary? When can you join?",
                            "Can you work our shift timings and reach the company every day?",
                            "Is there any gap in your career? Why?"),
                    List.of(
                            "உங்களைப் பற்றியும் உங்கள் குடும்பத்தைப் பற்றியும் சொல்லுங்கள்.",
                            "கடைசி வேலையை ஏன் விட்டீர்கள்? அல்லது இப்போது ஏன் வேலை தேடுகிறீர்கள்?",
                            "எங்களிடம் ஏன் வேலை செய்ய விரும்புகிறீர்கள்?",
                            "எதிர்பார்க்கும் சம்பளம் எவ்வளவு? எப்போது வேலையில் சேர முடியும்?",
                            "எங்கள் ஷிப்ட் நேரத்தில் வேலை செய்ய முடியுமா? தினமும் நிறுவனத்துக்கு வர முடியுமா?",
                            "வேலையில் இடைவெளி ஏதாவது இருக்கிறதா? ஏன்?")),
            new Guide("AO", "AO round", "Simple work knowledge and how the person handles the job",
                    List.of(
                            "What work did you do every day in your last job?",
                            "Which computer work do you know (Excel, Tally, typing, email)?",
                            "How do you keep your work correct? Tell one example.",
                            "How do you finish your work on time when there is a lot of work?",
                            "How do you keep bills, records and files safe and in order?",
                            "What will you do if you make a mistake or do not know something?"),
                    List.of(
                            "கடைசி வேலையில் தினமும் என்ன வேலை செய்தீர்கள்?",
                            "கம்ப்யூட்டரில் என்ன வேலை தெரியும்? (எக்செல், டேலி, டைப்பிங், இமெயில்)",
                            "உங்கள் வேலையை தவறில்லாமல் எப்படி வைத்துக்கொள்வீர்கள்? ஒரு உதாரணம் சொல்லுங்கள்.",
                            "வேலை அதிகமாக இருக்கும்போது நேரத்துக்குள் எப்படி முடிப்பீர்கள்?",
                            "பில், ரெக்கார்டு, ஃபைல்களை பாதுகாப்பாகவும் ஒழுங்காகவும் எப்படி வைப்பீர்கள்?",
                            "தவறு செய்துவிட்டால் அல்லது ஒன்று தெரியவில்லை என்றால் என்ன செய்வீர்கள்?")),
            new Guide("MD", "MD round", "Final decision: attitude, stability and salary",
                    List.of(
                            "Why should we select you?",
                            "How long will you stay with us?",
                            "What will you do in your first 3 months?",
                            "What is the lowest salary you will accept?",
                            "Do you have any question for us?"),
                    List.of(
                            "உங்களை நாங்கள் ஏன் தேர்வு செய்ய வேண்டும்?",
                            "எங்களிடம் எவ்வளவு காலம் வேலை செய்வீர்கள்?",
                            "முதல் 3 மாதத்தில் என்ன செய்வீர்கள்?",
                            "குறைந்தபட்சம் எவ்வளவு சம்பளம் ஏற்றுக்கொள்வீர்கள்?",
                            "எங்களிடம் உங்களுக்கு ஏதாவது கேள்வி இருக்கிறதா?")));

    /** One list for each post (sub-work) in the application form. Matched on the candidate's position. */
    public static final List<PostGuide> POSTS = List.of(
            new PostGuide("Machine Operator",
                    List.of(
                            "Which machines have you run, and for how long?",
                            "What do you check on the machine before you start?",
                            "Which safety rules do you follow at work?",
                            "What will you do if the machine stops or makes a strange noise?",
                            "Can you work in shifts and do overtime when needed?"),
                    List.of(
                            "எந்த இயந்திரங்களை இயக்கியிருக்கிறீர்கள்? எவ்வளவு காலம்?",
                            "இயந்திரத்தை தொடங்கும் முன் என்ன சரிபார்ப்பீர்கள்?",
                            "வேலையில் என்ன பாதுகாப்பு விதிகளை பின்பற்றுகிறீர்கள்?",
                            "இயந்திரம் நின்றுவிட்டால் அல்லது வித்தியாசமான சத்தம் வந்தால் என்ன செய்வீர்கள்?",
                            "ஷிப்ட் மற்றும் தேவைப்பட்டால் ஓவர்டைம் வேலை செய்ய முடியுமா?")),
            new PostGuide("Helper",
                    List.of(
                            "Have you done factory or helper work before? What work?",
                            "Can you lift and carry weight and stand for long hours?",
                            "How do you follow instructions from the supervisor?",
                            "Are you ready for night shift and Sunday work if needed?",
                            "Which safety rules do you know?"),
                    List.of(
                            "இதற்கு முன் தொழிற்சாலை அல்லது ஹெல்பர் வேலை செய்திருக்கிறீர்களா? என்ன வேலை?",
                            "எடை தூக்கவும் நீண்ட நேரம் நின்று வேலை செய்யவும் முடியுமா?",
                            "சூப்பர்வைசர் சொல்வதை எப்படி பின்பற்றுவீர்கள்?",
                            "தேவைப்பட்டால் இரவு ஷிப்ட் மற்றும் ஞாயிற்றுக்கிழமை வேலை செய்யத் தயாரா?",
                            "என்ன பாதுகாப்பு விதிகள் தெரியும்?")),
            new PostGuide("Supervisor",
                    List.of(
                            "How many people did you handle, and in which work?",
                            "How do you give work to the team and check it is done?",
                            "What do you do when a worker is absent or two workers fight?",
                            "How do you meet the daily production target?",
                            "What reports or records did you keep?"),
                    List.of(
                            "எத்தனை பேரை நிர்வகித்திருக்கிறீர்கள்? எந்த வேலையில்?",
                            "குழுவுக்கு வேலை கொடுத்து அது முடிந்ததா என்று எப்படி சரிபார்ப்பீர்கள்?",
                            "ஒரு தொழிலாளர் வரவில்லை அல்லது இருவர் சண்டையிட்டால் என்ன செய்வீர்கள்?",
                            "தினசரி உற்பத்தி இலக்கை எப்படி அடைவீர்கள்?",
                            "என்ன அறிக்கைகள் அல்லது பதிவுகளை வைத்திருந்தீர்கள்?")),
            new PostGuide("QC Inspector",
                    List.of(
                            "How do you check the quality of a product?",
                            "Which defects do you know in this work?",
                            "What will you do when you find a defect?",
                            "Which measuring tools or instruments have you used?",
                            "How do you keep the inspection records?"),
                    List.of(
                            "ஒரு பொருளின் தரத்தை எப்படி சோதிப்பீர்கள்?",
                            "இந்த வேலையில் என்ன குறைபாடுகள் தெரியும்?",
                            "குறைபாடு கண்டுபிடித்தால் என்ன செய்வீர்கள்?",
                            "என்ன அளவீட்டு கருவிகளை பயன்படுத்தியிருக்கிறீர்கள்?",
                            "ஆய்வு பதிவுகளை எப்படி வைத்திருப்பீர்கள்?")),
            new PostGuide("Lab Assistant",
                    List.of(
                            "Which tests or sample preparation have you done?",
                            "Which safety rules do you follow when you handle chemicals?",
                            "How do you write and keep the test records?",
                            "How do you clean and take care of the lab equipment?",
                            "What will you do if a test result looks wrong?"),
                    List.of(
                            "என்ன சோதனைகள் அல்லது மாதிரி தயாரிப்பு செய்திருக்கிறீர்கள்?",
                            "ரசாயனங்களை கையாளும்போது என்ன பாதுகாப்பு விதிகளை பின்பற்றுவீர்கள்?",
                            "சோதனை பதிவுகளை எப்படி எழுதி வைப்பீர்கள்?",
                            "ஆய்வகக் கருவிகளை எப்படி சுத்தம் செய்து பராமரிப்பீர்கள்?",
                            "சோதனை முடிவு தவறாகத் தெரிந்தால் என்ன செய்வீர்கள்?")),
            new PostGuide("Electrician",
                    List.of(
                            "Do you have ITI or a wiring licence? What work have you done (wiring, motor, panel)?",
                            "How do you make the work safe before you start (switch off, lock, test)?",
                            "How do you find the fault when a motor or machine stops?",
                            "Can you read a simple circuit diagram?",
                            "Can you come for an urgent breakdown at any time?"),
                    List.of(
                            "ஐடிஐ அல்லது வயரிங் லைசென்ஸ் இருக்கிறதா? என்ன வேலை செய்திருக்கிறீர்கள்? (வயரிங், மோட்டார், பேனல்)",
                            "வேலையைத் தொடங்கும் முன் பாதுகாப்பாக எப்படி செய்வீர்கள்? (சுவிட்ச் ஆஃப், லாக், டெஸ்ட்)",
                            "மோட்டார் அல்லது இயந்திரம் நின்றால் பழுதை எப்படி கண்டுபிடிப்பீர்கள்?",
                            "எளிய சர்க்யூட் வரைபடத்தைப் படிக்க முடியுமா?",
                            "அவசர பிரேக்டவுனுக்கு எந்த நேரத்திலும் வர முடியுமா?")),
            new PostGuide("Accountant",
                    List.of(
                            "Which accounting software do you know (Tally, Excel)?",
                            "What daily entries have you done (cash, bank, sales, purchase)?",
                            "How do you match the bank statement with your books?",
                            "What do you know about GST and TDS?",
                            "What work do you do at month end?"),
                    List.of(
                            "என்ன கணக்கு மென்பொருள் தெரியும்? (டேலி, எக்செல்)",
                            "தினசரி என்ன பதிவுகள் செய்திருக்கிறீர்கள்? (பணம், வங்கி, விற்பனை, கொள்முதல்)",
                            "வங்கி அறிக்கையை உங்கள் கணக்கு புத்தகத்துடன் எப்படி பொருத்துவீர்கள்?",
                            "ஜிஎஸ்டி மற்றும் டிடிஎஸ் பற்றி என்ன தெரியும்?",
                            "மாத இறுதியில் என்ன வேலை செய்வீர்கள்?")),
            new PostGuide("Data Entry",
                    List.of(
                            "What is your typing speed? (Please give a small typing test.)",
                            "How well do you know Excel (sort, filter, simple formulas)?",
                            "How do you check that your entries have no mistakes?",
                            "Have you worked with private data? How do you keep it safe?",
                            "Can you finish a large amount of work on time?"),
                    List.of(
                            "உங்கள் டைப்பிங் வேகம் என்ன? (சிறிய டைப்பிங் டெஸ்ட் கொடுங்கள்.)",
                            "எக்செல் எவ்வளவு தெரியும்? (சார்ட், ஃபில்டர், எளிய ஃபார்முலா)",
                            "உங்கள் பதிவுகளில் தவறு இல்லை என்று எப்படி சரிபார்ப்பீர்கள்?",
                            "ரகசிய தகவல்களுடன் வேலை செய்திருக்கிறீர்களா? அதை எப்படி பாதுகாப்பீர்கள்?",
                            "அதிக வேலையை நேரத்துக்குள் முடிக்க முடியுமா?")),
            new PostGuide("Administrative Officer",
                    List.of(
                            "Which office work have you done (records, attendance, letters, visitors)?",
                            "How well do you know Word, Excel and email?",
                            "How do you keep files and documents in order?",
                            "How do you work with other departments?",
                            "What do you do when many urgent works come together?"),
                    List.of(
                            "என்ன அலுவலக வேலை செய்திருக்கிறீர்கள்? (ரெக்கார்டு, வருகைப் பதிவு, கடிதம், பார்வையாளர்)",
                            "வேர்டு, எக்செல், இமெயில் எவ்வளவு தெரியும்?",
                            "ஃபைல்கள் மற்றும் ஆவணங்களை எப்படி ஒழுங்காக வைப்பீர்கள்?",
                            "மற்ற துறைகளுடன் எப்படி இணைந்து வேலை செய்வீர்கள்?",
                            "பல அவசர வேலைகள் ஒன்றாக வந்தால் என்ன செய்வீர்கள்?")),
            new PostGuide("Receptionist",
                    List.of(
                            "How do you welcome visitors and answer phone calls?",
                            "Can you speak clearly in Tamil and English?",
                            "What will you do if a visitor is angry?",
                            "How do you keep the visitor register, calls and courier?",
                            "How well do you know basic computer work?"),
                    List.of(
                            "பார்வையாளர்களை எப்படி வரவேற்பீர்கள்? போன் அழைப்புகளுக்கு எப்படி பதில் சொல்வீர்கள்?",
                            "தமிழிலும் ஆங்கிலத்திலும் தெளிவாக பேச முடியுமா?",
                            "ஒரு பார்வையாளர் கோபமாக இருந்தால் என்ன செய்வீர்கள்?",
                            "பார்வையாளர் பதிவேடு, அழைப்புகள், கூரியரை எப்படி பராமரிப்பீர்கள்?",
                            "அடிப்படை கம்ப்யூட்டர் வேலை எவ்வளவு தெரியும்?")),
            new PostGuide("HR",
                    List.of(
                            "What HR work have you done (hiring, attendance, leave, salary records)?",
                            "How do you handle a complaint from an employee?",
                            "What do you know about PF, ESI and labour rules?",
                            "How do you keep employee records private?",
                            "How do you fix a problem between two employees?"),
                    List.of(
                            "என்ன HR வேலை செய்திருக்கிறீர்கள்? (ஆட்சேர்ப்பு, வருகை, விடுப்பு, சம்பள பதிவு)",
                            "ஒரு ஊழியரின் புகாரை எப்படி கையாள்வீர்கள்?",
                            "பிஎஃப், இஎஸ்ஐ, தொழிலாளர் விதிகள் பற்றி என்ன தெரியும்?",
                            "ஊழியர் பதிவுகளை ரகசியமாக எப்படி வைப்பீர்கள்?",
                            "இரண்டு ஊழியர்களுக்கு இடையேயான பிரச்சினையை எப்படி தீர்ப்பீர்கள்?")));

    private static final Pattern ROUND = Pattern.compile("(?<![A-Za-z])(HR|AO|MD)(?![A-Za-z])", Pattern.CASE_INSENSITIVE);

    private InterviewQuestionGuide() {}

    /** The guide for a round name such as "HR", "AO round" or "MD - final"; empty for anything else. */
    public static Optional<Guide> forRound(String roundName) {
        if (roundName == null) return Optional.empty();
        Matcher m = ROUND.matcher(roundName);
        if (!m.find()) return Optional.empty();
        String key = m.group(1).toUpperCase();
        return GUIDES.stream().filter(g -> g.key().equals(key)).findFirst();
    }

    /** The questions for the post a candidate applied for (for example "Data Entry"); empty if it is not one of the posts. */
    public static Optional<PostGuide> forPost(String position) {
        if (position == null || position.isBlank()) return Optional.empty();
        String p = position.trim();
        return POSTS.stream().filter(g -> g.post().equalsIgnoreCase(p)).findFirst();
    }
}
