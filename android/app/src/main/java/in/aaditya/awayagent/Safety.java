package in.aaditya.awayagent;

import java.util.Locale;
import java.util.regex.Pattern;

final class Safety {
    // Conservative filter, not a reliable sensitive-information detector.
    private static final Pattern BLOCK = Pattern.compile(
        "(?iu)(https?://|www\\.|\\b(otp|password|passcode|pin|cvv|aadhaar|aadhar|pan card|upi|bank|payment|paytm|transaction|money|loan|account number|transfer|urgent|emergency|hospital|accident|suicide|ambulance|police|help me|otp code|private|confidential|secret)\\b|[0-9]{4,}|पैसे|पासवर्ड|आपात|दुर्घटना|अस्पताल|जल्दी मदद)");
    static boolean sensitive(String text) {
        if (text == null || text.trim().isEmpty() || text.length()>700) return true;
        return BLOCK.matcher(text).find() ||
            text.toLowerCase(Locale.ROOT).contains("ai assistant:");
    }
}
