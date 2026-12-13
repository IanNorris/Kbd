package kbd.words;

public final class ContractionsTest {
    public static void main(String[] args) {
        checkOffer("im", "I'm", false);
        checkOffer("Im", "I'm", false);
        checkOffer("ive", "I've", false);
        checkOffer("dont", "don't", false);
        checkOffer("Dont", "Don't", false);
        checkOffer("youre", "you're", false);
        checkOffer("Youd", "You'd", false);
        checkOffer("youve", "you've", false);
        checkOffer("couldve", "could've", false);
        checkOffer("wouldnt", "wouldn't", false);
        checkOffer("theyre", "they're", false);
        checkOffer("whatd", "what'd", false);

        checkOffer("ill", "I'll", true);
        checkOffer("well", "we'll", true);
        checkOffer("its", "it's", true);
        checkOffer("Were", "We're", true);
        checkOffer("shell", "she'll", true);
        checkOffer("Shell", "She'll", true);
        checkOffer("wont", "won't", true);
        checkOffer("cant", "can't", true);
        checkOffer("lets", "let's", true);
        checkOffer("id", "I'd", true);
        checkOffer("shed", "she'd", true);
        checkOffer("wed", "we'd", true);
        checkOffer("hows", "how's", true);
        checkOffer("whys", "why's", true);

        String[] absent = {null, "", "i", "IM", "DONT", "dont2", "doNt", "heLL",
            "dont_use", "we.re", "im@example", "don't", "don’t", "Johns", "james", "dogs", "dônt"};
        for (String text : absent) checkOffer(text, "", false);
    }

    private static void checkOffer(String input, String offer, boolean ambiguous) {
        String actual = Contractions.offer(input);
        if (!actual.equals(offer) || Contractions.ambiguous(input) != ambiguous) {
            throw new AssertionError("Unexpected contraction policy for " + input + ": " + actual);
        }
    }
}
