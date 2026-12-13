package kbd.words;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

public final class JoinedTokenTest {
    private static final String APP = "example.editor";
    private static final int CENTER = 1;

    public static void main(String[] args) throws Exception {
        completesIdentifierSegments();
        startsSegmentsWithShift();
        completesDomains();
        completesAddressHistory();
        protectsTextAndLearning();
    }

    private static void completesIdentifierSegments() throws Exception {
        Field field = new Field("GetWid");
        field.accept("Widget");
        equal("GetWidget", field.text);
        field.type("Wid");
        field.accept("Width");
        equal("GetWidgetWidth", field.text);
        field.backspace();
        equal("GetWidgetWid", field.text);

        field = new Field("get_wid");
        field.accept("widget");
        field.type("_");
        field.type("wid");
        field.accept("width");
        field.type(" ");
        equal("get_widget_width ", field.text);

        field = new Field("HTTPWid");
        field.accept("Widget");
        equal("HTTPWidget", field.text);
    }

    private static void startsSegmentsWithShift() throws Exception {
        Field field = new Field("Ge");
        field.accept("Get");
        field.shift();
        field.type("Wid");
        field.accept("Widget");
        field.shift();
        field.type("Wid");
        field.accept("Width");
        field.type(" ");
        equal("GetWidgetWidth ", field.text);

        field = new Field("Ge");
        field.accept("Get");
        field.shift();
        field.backspace();
        equal("Ge", field.text);
        field.accept("Get");
        field.type("wid");
        equal("Get wid", field.text);
    }

    private static void completesDomains() throws Exception {
        Field field = new Field("Try www.MyDoma");
        field.accept("Domain");
        equal("Try www.MyDomain", field.text);
        field.type(".");
        equal("Try www.MyDomain.", field.text);
        equal(".com", field.editor.suggestions(field.text)[CENTER]);
        field.accept(".com");
        equal("Try www.MyDomain.com", field.text);
        field.backspace();
        equal("Try www.MyDomain.", field.text);
        field.accept(".co.uk");
        field.type(" ");
        equal("Try www.MyDomain.co.uk ", field.text);

        field = new Field("https://doma");
        field.accept("domain");
        equal("https://domain", field.text);
        field.type("/Wid");
        equal("", field.editor.suggestions(field.text)[CENTER]);
        field.type("?ref=user@Doma");
        equal("", field.editor.suggestions(field.text)[CENTER]);

        field = new Field("doma");
        field.editor.setAddressMode(true);
        field.accept("domain");
        field.type(".");
        field.type("n");
        field.accept(".net");
        equal("domain.net", field.text);
    }

    private static void completesAddressHistory() throws Exception {
        AddressBook book = new AddressBook();
        for (int occurrence = 0; occurrence < 2; occurrence++) {
            book.remember("owner@mycustomdomain");
            book.remember("mydomain.net");
        }

        Field field = new Field("Ask Someone");
        field.editor.setAddressBook(book);
        field.type("@");
        field.accept("@mycustomdomain");
        equal("Ask Someone@mycustomdomain", field.text);
        field.backspace();
        equal("Ask Someone@", field.text);

        field = new Field("@");
        field.editor.setAddressBook(book);
        field.accept("@mycustomdomain");
        equal("@mycustomdomain", field.text);

        field = new Field("Try MyDomain");
        field.editor.setAddressBook(book);
        field.type(".");
        equal("Try MyDomain.", field.text);
        field.accept(".net");
        equal("Try MyDomain.net", field.text);

        field = new Field("Own");
        field.editor.setAddressMode(true);
        field.editor.setAddressBook(book);
        field.accept("Owner@mycustomdomain");
        equal("Owner@mycustomdomain", field.text);
    }

    private static void protectsTextAndLearning() throws Exception {
        Field field = new Field("get_teh");
        field.type(" ");
        equal("get_teh ", field.text);

        field = new Field("Hello");
        field.type(".");
        equal("Hello. ", field.text);

        field = new Field("Try JavaScript");
        equal("JavaScript", field.editor.suggestions(field.text)[CENTER]);
        field.accept("JavaScript");
        field.type("is");
        equal("Try JavaScript is", field.text);

        field = new Field("okay ");
        field.type("LoL");
        equal("LoL", field.editor.suggestions(field.text)[CENTER]);
        field.accept("LoL");
        field.type("yes");
        equal("okay LoL yes", field.text);

        Predictor predictor = predictor();
        predictor.learn(APP, Collections.emptyList(), "widening");
        Field personal = new Field("get_wideni", predictor, false);
        personal.accept("widening");
        equal("get_widening", personal.text);

        String before = predictor.encode();
        field = new Field("", predictor, false);
        field.editor.setAddressMode(true);
        field.type("doma");
        field.accept("domain");
        field.type(" ");
        field.type("hello");
        field.type(" ");
        field.type("x");
        equal(before, predictor.encode());

        field = new Field("www.MyDoma", predictor, true);
        field.editor.setAddressMode(true);
        field.shift();
        equal("", field.editor.suggestions(field.text)[CENTER]);
        field.type(".");
        equal("www.MyDoma.", field.text);
    }

    private static Predictor predictor() throws Exception {
        Map<String, Integer> counts = new HashMap<>();
        counts.put("domain", 300);
        counts.put("get", 500);
        counts.put("widget", 300);
        counts.put("width", 200);
        counts.put("scripts", 200);
        Predictor predictor = new Predictor();
        predictor.setLanguageTools(null, WordLexicon.fromCounts(counts));
        return predictor;
    }

    private static void equal(String expected, String actual) {
        if (!expected.equals(actual)) throw new AssertionError("Expected [" + expected + "], got [" + actual + "]");
    }

    private static final class Field {
        final Editor editor;
        String text;

        Field(String text) throws Exception {
            this(text, predictor(), false);
        }

        Field(String text, Predictor predictor, boolean literal) {
            this.text = text;
            this.editor = new Editor(predictor, APP, literal, true);
        }

        void accept(String choice) {
            String[] offers = editor.suggestions(text);
            int index = Arrays.asList(offers).indexOf(choice);
            if (index < 0) throw new AssertionError("Expected [" + choice + "] in " + Arrays.toString(offers)
                    + " for [" + text + "]");
            apply(editor.accept(text, index));
        }

        void shift() { editor.shiftBoundary(text); }
        void type(String value) { apply(editor.type(text, value)); }
        void backspace() { apply(editor.backspace(text)); }

        private void apply(Edit edit) {
            text = text.substring(0, text.length() - edit.remove) + edit.insert;
        }
    }
}
