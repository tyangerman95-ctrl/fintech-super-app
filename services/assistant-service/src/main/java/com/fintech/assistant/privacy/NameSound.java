package com.fintech.assistant.privacy;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

final class NameSound {

    private static final int SHORTEST_INFLECTED = 3;
    private static final Map<Character, String> CYRILLIC = Map.ofEntries(
            Map.entry('а', "a"), Map.entry('ә', "a"), Map.entry('б', "b"), Map.entry('в', "v"),
            Map.entry('г', "g"), Map.entry('ғ', "g"), Map.entry('д', "d"), Map.entry('е', "e"),
            Map.entry('ё', "e"), Map.entry('ж', "j"), Map.entry('з', "z"), Map.entry('и', "i"),
            Map.entry('й', "i"), Map.entry('і', "i"), Map.entry('к', "k"), Map.entry('қ', "k"),
            Map.entry('л', "l"), Map.entry('м', "m"), Map.entry('н', "n"), Map.entry('ң', "n"),
            Map.entry('о', "o"), Map.entry('ө', "o"), Map.entry('п', "p"), Map.entry('р', "r"),
            Map.entry('с', "s"), Map.entry('т', "t"), Map.entry('у', "u"), Map.entry('ұ', "u"),
            Map.entry('ү', "u"), Map.entry('ф', "f"), Map.entry('х', "h"), Map.entry('һ', "h"),
            Map.entry('ц', "ts"), Map.entry('ч', "č"), Map.entry('ш', "š"), Map.entry('щ', "š"),
            Map.entry('ъ', ""), Map.entry('ы', "i"), Map.entry('ь', ""), Map.entry('э', "e"),
            Map.entry('ю', "iu"), Map.entry('я', "ia"));
    private static final Set<String> KAZAKH_ENDINGS = Set.of("ga", "ge", "ka", "ke", "na", "ne", "dan", "den", "tan",
            "ten", "nan", "nen", "nin", "din", "tin", "di", "ti", "ni", "da", "de", "ta", "te", "men", "ben", "pen");
    private static final Set<String> ENDINGS_AFTER_CONSONANT = Set.of("a", "u", "om", "em", "e", "i", "iu", "ia",
            "ov", "am", "ami", "ah");
    private static final Set<String> ENDINGS_INSTEAD_OF_VOWEL = Set.of("a", "i", "e", "u", "iu", "oi", "ei", "oiu",
            "eiu");

    private static final Set<String> SAME_INITIAL_IN_LATIN = Set.of("sš", "kč", "jz", "hk", "kt", "dj", "ei");

    private NameSound() {
    }

    static String of(String word) {
        String lower = word.toLowerCase(Locale.ROOT);
        String latin = lower.chars().mapToObj(letter -> (char) letter)
                .map(letter -> CYRILLIC.getOrDefault(letter, letter.toString()))
                .collect(Collectors.joining());
        return withoutRepeats(latinSound(latin));
    }

    static boolean isFormOf(String word, String name) {
        String heard = of(word);
        String known = of(name);
        if (heard.equals(known)) {
            return !known.isEmpty();
        }
        return known.length() >= SHORTEST_INFLECTED && forms(known).anyMatch(heard::equals);
    }

    static boolean mayStartAlike(String one, String other) {
        String first = of(one).substring(0, 1);
        String second = of(other).substring(0, 1);
        return first.equals(second) || SAME_INITIAL_IN_LATIN.contains(first + second)
                || SAME_INITIAL_IN_LATIN.contains(second + first);
    }

    private static Stream<String> forms(String name) {
        Stream<String> kazakh = KAZAKH_ENDINGS.stream().map(name::concat);
        if (!endsWithVowel(name)) {
            return Stream.concat(kazakh, ENDINGS_AFTER_CONSONANT.stream().map(name::concat))
                    .map(NameSound::withoutRepeats);
        }
        String stem = name.substring(0, name.length() - 1);
        Stream<String> russian = ENDINGS_INSTEAD_OF_VOWEL.stream().map(stem::concat);
        if (name.endsWith("i")) {
            russian = Stream.concat(russian, Stream.of(name + "a", name + "u", stem + "m", stem));
        }
        if (name.endsWith("e")) {
            kazakh = Stream.concat(kazakh, KAZAKH_ENDINGS.stream().map(ending -> stem + "a" + ending));
        }
        if (name.endsWith("ia")) {
            String root = stem.substring(0, stem.length() - 1);
            russian = Stream.concat(russian, Stream.of(stem, root + "e", root + "ei"));
        }
        return Stream.concat(kazakh, russian).map(NameSound::withoutRepeats);
    }

    private static String latinSound(String word) {
        return withoutAccents(word)
                .replace("zh", "j").replace("dj", "j")
                .replace("sh", "š").replace("ch", "č")
                .replace("kh", "h").replace("ph", "f").replace("gh", "g")
                .replace("ck", "k").replace("q", "k").replace("w", "v").replace("x", "ks")
                .replaceAll("^ye", "e").replace("y", "i")
                .replaceAll("c(?=[ei])", "s").replace("c", "k")
                .replaceAll("h(?=[^aeiou])", "");
    }

    private static String withoutAccents(String word) {
        return word.codePoints()
                .mapToObj(Character::toString)
                .map(letter -> letter.equals("š") || letter.equals("č") ? letter
                        : Normalizer.normalize(letter, Normalizer.Form.NFD).replaceAll("\\p{M}", ""))
                .collect(Collectors.joining());
    }

    private static String withoutRepeats(String word) {
        return word.replaceAll("(.)\\1+", "$1");
    }

    private static boolean endsWithVowel(String word) {
        return "aeiou".indexOf(word.charAt(word.length() - 1)) >= 0;
    }
}
