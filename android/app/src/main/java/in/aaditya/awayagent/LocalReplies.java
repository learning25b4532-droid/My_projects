package in.aaditya.awayagent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A deliberately small offline multinomial Naive Bayes intent classifier.
 * Its vocabulary comes only from synthetic examples bundled with the app.
 * It cannot generate arbitrary text or learn from private conversations.
 */
final class LocalReplies {
    private static final Pattern WORD = Pattern.compile("[\\p{L}\\p{M}]+");
    private static final String[][] TRAIN = {
        {"greeting","hi","hello","hey","good morning","good evening","how are you","kaise ho","namaste","hello bhai","क्या हाल है","नमस्ते","कैसे हो"},
        {"call","call me","please call","can we talk","phone me","ring me","call karna","phone kar dena","baat karni hai","call kar bhai","कॉल करना","फोन करो","बात करनी है"},
        {"plan","are you coming","when are you free","can we meet","tomorrow plan","see you tomorrow","what time will you come","kal aaoge","milna hai","kab free ho","कल आओगे","कब मिलोगे","क्या प्लान है"},
        {"question","what do you think","can you explain","tell me about it","do you know","how does it work","what is this","batao kya hai","kaise karna hai","एक सवाल है","क्या है","कैसे करना है"},
        {"thanks","thank you","thanks a lot","much appreciated","thank you so much","shukriya","dhanyavaad","thanks bhai","बहुत धन्यवाद","शुक्रिया"},
        {"hold","please help me","i am scared","i feel unsafe","someone is hurt","i am crying","i need help immediately","this is personal","please keep this between us","i am having a panic attack","mujhe darr lag raha hai","meri tabiyat kharab hai","मुझे मदद चाहिए","बहुत ज़रूरी है","मदद करो","कोई खतरा है"}
    };
    private static final Map<String,Map<String,Integer>> COUNTS=new HashMap<>();
    private static final Map<String,Integer> TOTALS=new HashMap<>();
    private static final Set<String> VOCAB=new HashSet<>();
    private static final Set<String> ROMAN_HINTS=new HashSet<>();
    static {
        for(String[] row:TRAIN) {
            Map<String,Integer> counts=new HashMap<>(); int total=0;
            for(int i=1;i<row.length;i++) {
                Matcher matcher=WORD.matcher(row[i].toLowerCase(Locale.ROOT));
                while(matcher.find()) {
                    String token=matcher.group();
                    counts.put(token,counts.getOrDefault(token,0)+1);
                    VOCAB.add(token); total++;
                }
            }
            COUNTS.put(row[0],counts); TOTALS.put(row[0],total);
        }
        for(String word:"bhai kaise ho namaste kal kab aaoge milna karna karo dena baat hai kya batao kaisa shukriya dhanyavaad mujhe darr lag raha nahi tum aap tabiyat kharab".split(" ")) ROMAN_HINTS.add(word);
    }

    static String intent(String message) {
        double best=Double.NEGATIVE_INFINITY, second=Double.NEGATIVE_INFINITY;
        String winner="other"; int recognized=0;
        Matcher probe=WORD.matcher(message.toLowerCase(Locale.ROOT));
        while(probe.find()) if(VOCAB.contains(probe.group())) recognized++;
        if(recognized==0) return "other";
        for(String[] row:TRAIN) {
            String label=row[0]; double score=0.0;
            Matcher m=WORD.matcher(message.toLowerCase(Locale.ROOT));
            while(m.find()) {
                String token=m.group(); if(!VOCAB.contains(token)) continue;
                int wordCount=COUNTS.get(label).getOrDefault(token,0);
                score+=Math.log((wordCount+1.0)/(TOTALS.get(label)+VOCAB.size()));
            }
            if(score>best) {second=best;best=score;winner=label;}
            else if(score>second) second=score;
        }
        // Err on the side of withholding a reply if the hold class wins.
        if("hold".equals(winner)) return "hold";
        if(best-second<0.35) return "other";
        return winner;
    }

    private static String language(String message) {
        for(int i=0;i<message.length();i++) if(Character.UnicodeBlock.of(message.charAt(i))==Character.UnicodeBlock.DEVANAGARI) return "hi";
        Matcher m=WORD.matcher(message.toLowerCase(Locale.ROOT));
        while(m.find()) if(ROMAN_HINTS.contains(m.group())) return "hinglish";
        return "en";
    }

    static String reply(String text) {
        if(Safety.sensitive(text)) return null;
        String lower=text.toLowerCase(Locale.ROOT);
        if(lower.contains("help")||lower.contains("unsafe")||lower.contains("blood")||lower.contains("hurt")||lower.contains("darr")||
           lower.contains("tabiyat")||lower.contains("mujhe madad")||lower.contains("मदद")||lower.contains("ज़रूरी")||lower.contains("खतरा")) return null;
        String intent=intent(text);
        if("hold".equals(intent)) return null;
        switch(language(text)) {
            case "hi":
                switch(intent) {
                    case "greeting": return "नमस्ते! आदित्य अभी उपलब्ध नहीं हैं। लौटने पर वे आपका संदेश देख सकते हैं।";
                    case "call": return "आदित्य अभी कॉल के लिए उपलब्ध नहीं हैं। कृपया अपना संदेश यहीं छोड़ दें।";
                    case "plan": return "आदित्य अभी उपलब्ध नहीं हैं। मैं उनकी योजना की पुष्टि नहीं कर सकता।";
                    case "question": return "आदित्य अभी उपलब्ध नहीं हैं, इसलिए मैं उनकी ओर से जवाब नहीं दे सकता।";
                    case "thanks": return "धन्यवाद! आदित्य लौटने पर आपका संदेश देख सकते हैं।";
                    default: return "आदित्य अभी उपलब्ध नहीं हैं। कृपया अपना संदेश यहीं छोड़ दें।";
                }
            case "hinglish":
                switch(intent) {
                    case "greeting": return "Hey! Aaditya abhi available nahi hai. Wapas aakar woh tumhara message dekh sakta hai.";
                    case "call": return "Aaditya abhi call ke liye available nahi hai. Apna message yahin chhod do.";
                    case "plan": return "Aaditya abhi available nahi hai, isliye main uska plan confirm nahi kar sakta. Uske reply ka wait kar lo.";
                    case "question": return "Question share karne ke liye thanks. Aaditya abhi available nahi hai, isliye main uski taraf se jawab nahi de sakta.";
                    case "thanks": return "Thanks! Aaditya wapas aakar tumhara message dekh sakta hai.";
                    default: return "Aaditya abhi available nahi hai. Apna message yahin chhod do.";
                }
            default:
                switch(intent) {
                    case "greeting": return "Hi! Aaditya is away right now. He can catch up with you when he's back.";
                    case "call": return "Aaditya isn't available for a call right now. Please leave your message here.";
                    case "plan": return "Aaditya is unavailable right now, so I can't confirm his plans. Please wait for his own reply.";
                    case "question": return "Thanks for your question. Aaditya is away, so I can't answer on his behalf.";
                    case "thanks": return "Thank you! Aaditya can read your message when he's back.";
                    default: return "Aaditya is away right now. Please leave your message here for him to read later.";
                }
        }
    }
}
