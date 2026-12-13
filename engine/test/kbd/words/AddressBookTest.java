package kbd.words;

import java.util.Arrays;

public final class AddressBookTest {
    public static void main(String[] args) {
        repeatedDomainsAndMailboxes();
        webAddressPrivacy();
        ownedEdits();
        damagedHistory();
    }

    private static void repeatedDomainsAndMailboxes() {
        AddressBook book = new AddressBook();
        book.remember("First+job@MyDomain.org");
        expect(book, "@");
        expect(book, "Fir");
        book.remember("second@mydomain.org");
        expect(book, "another@", "another@mydomain.org");
        expect(book, "@my", "@mydomain.org");
        expect(book, "www.MyDom", "www.MyDomain.org");
        expect(book, "Fir");
        book.remember("First+job@mydomain.org");
        expect(book, "Fir", "First+job@mydomain.org");
        book.setOfferMailboxes(false);
        expect(book, "Fir");
        expect(book, "different@", "different@mydomain.org");
        book.setOfferMailboxes(true);
        expect(book, "mailto:fir", "mailto:first+job@mydomain.org");
        book.remember("person@workplace");
        book.remember("person@workplace");
        expect(book, "@", "@mydomain.org", "@workplace");
        for (int i = 0; i < 3; i++) book.remember("new@workplace");
        expect(AddressBook.decode(book.encode()), "@", "@workplace", "@mydomain.org");
    }

    private static void webAddressPrivacy() {
        AddressBook book = new AddressBook();
        for (int i = 0; i < 2; i++) {
            book.remember("https://www.example.test/path/details?secret=hidden");
            book.remember("example.test#fragment");
            for (String invalid : Arrays.asList("http://user:password@example.test", "ab..cd@site.test",
                    "a@@test", "a@b.test/path", "a@-site.test", ".site.test", "https://user@site.test",
                    "127.0.0.1", "bad host", "a@x.2", "www.", "person@", "single", "token=foo@example.test")) {
                book.remember(invalid);
            }
        }
        expect(book, "", "example.test");
        expect(book, "https://www.Ex", "https://www.Example.test");
        expect(book, "@");
        assert !book.encode().contains("hidden") && !book.encode().contains("password");
    }

    private static void ownedEdits() {
        AddressBook book = new AddressBook();
        AddressRecorder recording = new AddressRecorder(book);
        for (int i = 0; i < 2; i++) {
            recording.record("unrelated@other.test", new Edit(0, " "));
            recording.record("preexisting", new Edit(0, "@other.test "));
            recording.record("", new Edit(0, "https://example.test/?param=!other@hidden.test "));
            recording.record("", new Edit(0, "dropped@other.test"));
            recording.reset();
            recording.record("", new Edit(0, "my@domain.orx"));
            recording.record("my@domain.orx", new Edit(1, ""));
            recording.record("my@domain.or", new Edit(0, "g"));
            recording.finish();
            recording.finish();
        }
        expect(book, "@", "@domain.org");
        expect(book, "my@", "my@domain.org");
        expect(book, "drop");
        expect(book, "pre");
        expect(book, "example.", "example.test");
        assert !book.encode().contains("hidden");
    }

    private static void damagedHistory() {
        AddressBook book = new AddressBook();
        String format = book.encode();
        String raw = format + "2\tvalid.test\n-5\tbad.test\n90\tsecret@example.test?token\n"
                + "bad\tinvalid.test\n\n";
        expect(AddressBook.decode(raw), "", "valid.test");
        expect(AddressBook.decode("unknown\n" + raw), "");
        for (int i = 0; i < 500; i++) book.remember("site" + i + ".test");
        assert !book.encode().contains("site0.test");
        assert book.encode().equals(AddressBook.decode(book.encode()).encode());
    }

    private static void expect(AddressBook book, String query, String... expected) {
        String[] actual = book.matches(query);
        if (!Arrays.equals(actual, expected)) throw new AssertionError(query + " -> " + Arrays.toString(actual));
    }
}
