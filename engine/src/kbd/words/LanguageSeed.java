package kbd.words;

import java.util.LinkedHashMap;
import java.util.Map;

final class LanguageSeed {
    static final String GENERAL_WORDS =
            "the be to of and a in that have I it for not on with he as you do at this but his by from "
            + "they we say her she or an will my one all would there their what so up out if about who "
            + "get which go me when make can like time no just him know take people into year your "
            + "good some could them see other than then now look only come its over think also back "
            + "after use two how our work first well way even new want because any these give day "
            + "most us is am are was were been being has had does did done don't didn't can't won't "
            + "couldn't wouldn't isn't aren't wasn't weren't I'm I'll I've I'd you're you'll you've "
            + "it's that's let's they're we're here's account actually again almost already always answer "
            + "ask away before believe better big both bring build busy buy call case change check "
            + "child close complete consider continue copy correct different down each early easy "
            + "end enough every example feel few find fine follow form found free friend full fun "
            + "great group happen happy hear help here high hold home hope house idea important keep "
            + "kind last later learn leave left less let life line little live local long lot love "
            + "made many may mean might miss more morning move much must name near need never next "
            + "nice night nothing number office old once open order own part place plan play point "
            + "possible present pretty probably problem put question read ready real really reason "
            + "receive remember reply right room run same school second send separate service set "
            + "show side small something sometimes soon sound start still stop such support sure "
            + "talk tell test thank thanks thing thought three through today together tomorrow too "
            + "top try turn under until update very wait walk watch week where while why without "
            + "word write yes yet yesterday add airport another atom available best broke "
            + "center clear company definitely delete details document evening finished "
            + "fix got guess hard hello hi hour language letter light match maybe meant meet "
            + "message minute month noon often okay online paper past phone please power quick "
            + "rain save schedule sent sorry split store strong suggestion summary text times "
            + "town trip understand version water weekend welcome wish world wrong";

    static final String TECHNICAL_WORDS =
            "Android API APK app argument array asynchronous backend bash binary bit browser byte cache "
            + "callback CLI client code compiler configuration console CPU cursor data database debug "
            + "desktop device directory driver editor emulator endpoint error event file filesystem "
            + "firmware flag float format function Git GPU hardware hash heap HTTP HTTPS IDE IME "
            + "index input interface IP Java JavaScript JSON kernel keyboard laptop latency library "
            + "Linux log loop memory method module network Nix null object offline package parser "
            + "password patch path pixel platform pointer port process protocol Python query RAM "
            + "reboot repository request response retry router runtime Rust script SDK server session "
            + "shell socket SQL stack state storage string syscall system terminal thread token "
            + "TTY tty TCP Ubuntu Unicode URL USB user UTF-8 variable virtual VM Wi-Fi window XML domain widget width height";

    static final String[] GENERAL_SENTENCES = {
        "I am happy to help", "I am going to work", "I am here for you", "I am ready",
        "thank you for your help", "thanks for the update", "let me know what you think",
        "do you want to talk", "how are you doing today", "what do you think about this",
        "see you tomorrow", "see you later", "can you help me", "can we try again",
        "I will call you later", "I will get back to you", "would you like some help",
        "have a good day", "have a great weekend", "that is a good idea",
        "did you get my message", "the airport terminal is open", "please let me know",
        "we can take a look", "this is a test", "I think so", "I do not know",
        "we need to get some more", "I want to go home", "have you had a chance",
        "we should be there soon", "good morning", "good night", "nice to meet you"
    };

    // Keep name and split evidence out of ordinary completions (e.g. tom → tomorrow).
    static final String[] BOUNDARY_SENTENCES = {
        "we can meet at noon", "let us meet tomorrow", "see you soon", "hello world",
        "good luck", "good morning", "thank you", "talk to you later", "on my way",
        "let me know", "can you help", "what time is it", "are you there", "I will be home",
        "send me the details", "come over tonight", "at the office", "in the morning",
        "call Tom after work", "call Sam today", "please call Ben", "ask Ben tomorrow",
        "tell Nina about it", "text Max later", "see Alex tomorrow", "ask Sarah first",
        "split the atom", "read the message", "take a look", "we should go"
    };

    static final String[] TECHNICAL_SENTENCES = {
        "the CPU cache is full", "open a terminal emulator", "open the terminal window",
        "a system call enters the kernel", "the device driver reads from the buffer",
        "the client sends a request", "the server returns a response", "build the APK",
        "check the error log", "the shell script runs in the terminal", "the keyboard is offline"
    };

    static final Map<String, String> CORRECTIONS = corrections();

    private LanguageSeed() {}

    private static Map<String, String> corrections() {
        Map<String, String> corrections = new LinkedHashMap<>();
        corrections.put("teh", "the");
        corrections.put("hte", "the");
        corrections.put("adn", "and");
        corrections.put("thsi", "this");
        corrections.put("wiht", "with");
        corrections.put("recieve", "receive");
        corrections.put("freind", "friend");
        corrections.put("seperate", "separate");
        corrections.put("definately", "definitely");
        corrections.put("becuase", "because");
        corrections.put("tommorow", "tomorrow");
        corrections.put("tset", "test");
        return corrections;
    }
}
