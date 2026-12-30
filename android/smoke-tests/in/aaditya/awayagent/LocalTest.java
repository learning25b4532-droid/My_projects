package in.aaditya.awayagent;

final class LocalTest {
    public static void main(String[] args) {
        if (!"greeting".equals(LocalReplies.intent("hello"))) throw new AssertionError("greeting");
        if (!"call".equals(LocalReplies.intent("call me"))) throw new AssertionError("call");
        if (!"plan".equals(LocalReplies.intent("kal aaoge"))) throw new AssertionError("Hinglish");
        if (!"thanks".equals(LocalReplies.intent("thanks"))) throw new AssertionError("thanks");
        if (!LocalReplies.reply("कल आओगे").contains("आदित्य")) throw new AssertionError("Hindi");
        for (String message: new String[]{"My OTP is 123456","please help me","मुझे मदद चाहिए"})
            if (LocalReplies.reply(message) != null) throw new AssertionError("sensitive message");
        System.out.println("Offline classifier smoke tests passed.");
    }
}
